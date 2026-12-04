package com.semillitas.backend.cierre;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.semillitas.backend.academico.AccesoAcademico;
import com.semillitas.backend.academico.EvaluacionRepository;
import com.semillitas.backend.academico.FamiliaController;
import com.semillitas.backend.asistencia.*;
import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.matricula.*;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CierreFlujoIntegralTest {

  @Mock NinoRepository ninos;
  @Mock MatriculaRepository matriculas;
  @Mock UsuarioRepository usuarios;
  @Mock SalonRepository salones;
  @Mock AuditoriaService auditoria;
  @Mock AsistenciaRepository asistencias;
  @Mock AsistenciaDocenteRepository asistenciasDocente;
  @Mock EvaluacionRepository evaluaciones;

  private Usuario crearUsuario(Long id, String dni, String rolNombre) {
    Rol rol = new Rol();
    rol.setNombre(rolNombre);
    Usuario u = new Usuario();
    u.setId(id);
    u.setDni(dni);
    u.setNombres("Usuario");
    u.setApellidos(rolNombre);
    u.setEmail(dni + "@semillitas.edu.pe");
    u.setRol(rol);
    u.setActivo(true);
    return u;
  }

  private Salon crearSalon(Long id, String nombre, int edad, String turno, int capacidad, Usuario docente) {
    Salon s = new Salon();
    s.setId(id);
    s.setNombre(nombre);
    s.setEdad(edad);
    s.setTurno(turno);
    s.setCapacidad(capacidad);
    s.setDocente(docente);
    return s;
  }

  @Test
  @DisplayName("Caso A/B: preinscribir con salonId válido matricula y asigna salón en una sola transacción")
  void preinscribirConSalonValidoMatriculaYAsignaSalon() {
    MatriculaService service = new MatriculaService(ninos, matriculas, usuarios, auditoria, salones);
    Usuario apoderado = crearUsuario(4L, "77722268", "PADRE");
    Usuario docente = crearUsuario(2L, "87654321", "DOCENTE");
    Salon aulaVerde = crearSalon(2L, "Aula Verde", 4, "MANANA", 15, docente);

    LocalDate fechaNac4Anios = RelojLima.hoy().minusYears(4).minusMonths(2);
    var req = new PreinscripcionRequest("78901234", "Adriel", "Castro", fechaNac4Anios, "77722268", 2L);

    when(usuarios.findByDni("77722268")).thenReturn(Optional.of(apoderado));
    when(ninos.findByDni("78901234")).thenReturn(Optional.empty());
    when(salones.findById(2L)).thenReturn(Optional.of(aulaVerde));
    when(ninos.countBySalonId(2L)).thenReturn(3L);
    when(ninos.save(any(Nino.class))).thenAnswer(inv -> {
      Nino n = inv.getArgument(0);
      n.setId(10L);
      return n;
    });
    when(matriculas.save(any(Matricula.class))).thenAnswer(inv -> {
      Matricula m = inv.getArgument(0);
      if (m.getId() == null) m.setId(25L);
      return m;
    });

    Matricula res = service.preinscribir(req, "12345678");

    assertEquals("MATRICULADO", res.getEstado());
    assertTrue(res.getCodigo().startsWith("MAT-" + RelojLima.anioActual() + "-00025"));
    verify(ninos).save(argThat(n -> Long.valueOf(2L).equals(n.getSalonId())));
    verify(auditoria).registrar(eq("12345678"), eq("matricula"), eq(25L), eq("INSERT"), isNull(),
        argThat(d -> d.contains("estado=MATRICULADO") && d.contains("salonId=2")));
  }

  @Test
  @DisplayName("Caso B: preinscribir en salón sin cupo lanza 409 CONFLICT sin persistir niño ni matrícula")
  void preinscribirEnSalonLlenoRechazaAtomicamente() {
    MatriculaService service = new MatriculaService(ninos, matriculas, usuarios, auditoria, salones);
    Usuario apoderado = crearUsuario(4L, "77722268", "PADRE");
    Salon aulaLlena = crearSalon(2L, "Aula Verde", 4, "MANANA", 15, null);

    var req = new PreinscripcionRequest(
        "78901235", "Lucía", "Paredes", RelojLima.hoy().minusYears(4), "77722268", 2L);

    when(usuarios.findByDni("77722268")).thenReturn(Optional.of(apoderado));
    when(ninos.findByDni("78901235")).thenReturn(Optional.empty());
    when(salones.findById(2L)).thenReturn(Optional.of(aulaLlena));
    when(ninos.countBySalonId(2L)).thenReturn(15L);

    ResponseStatusException ex =
        assertThrows(ResponseStatusException.class, () -> service.preinscribir(req, "12345678"));

    assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    verify(ninos, never()).save(any());
    verify(matriculas, never()).save(any());
    verifyNoInteractions(auditoria);
  }

  @Test
  @DisplayName("Caso B: preinscribir con edad distinta al salón lanza 400 BAD_REQUEST sin persistir")
  void preinscribirEdadIncompatibleRechazaAtomicamente() {
    MatriculaService service = new MatriculaService(ninos, matriculas, usuarios, auditoria, salones);
    Usuario apoderado = crearUsuario(4L, "77722268", "PADRE");
    Salon aula5Anios = crearSalon(3L, "Aula Azul", 5, "TARDE", 20, null);

    var req = new PreinscripcionRequest(
        "78901236", "Mateo", "Ruiz", RelojLima.hoy().minusYears(3), "77722268", 3L);

    when(usuarios.findByDni("77722268")).thenReturn(Optional.of(apoderado));
    when(ninos.findByDni("78901236")).thenReturn(Optional.empty());
    when(salones.findById(3L)).thenReturn(Optional.of(aula5Anios));
    when(ninos.countBySalonId(3L)).thenReturn(1L);

    ResponseStatusException ex =
        assertThrows(ResponseStatusException.class, () -> service.preinscribir(req, "12345678"));

    assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    verify(ninos, never()).save(any());
    verify(matriculas, never()).save(any());
  }

  @Test
  @DisplayName("Caso E: registrar asistencia repetida el mismo día actualiza el registro (no duplica)")
  void registrarAsistenciaMismoDiaHaceUpdate() {
    AccesoAcademico acceso = new AccesoAcademico(usuarios, salones, ninos);
    AsistenciaController controller =
        new AsistenciaController(asistencias, asistenciasDocente, ninos, usuarios, acceso, auditoria);

    Usuario docente = crearUsuario(2L, "87654321", "DOCENTE");
    Salon salon = crearSalon(2L, "Aula Verde", 4, "MANANA", 15, docente);
    Nino adriel = new Nino();
    adriel.setId(3L);
    adriel.setSalonId(2L);

    LocalDate hoy = RelojLima.hoy();
    Asistencia existente = new Asistencia();
    existente.setId(99L);
    existente.setNino(adriel);
    existente.setSalon(salon);
    existente.setFecha(hoy);
    existente.setEstado("ASISTIO");

    Principal principal = () -> "87654321";
    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(docente));
    when(salones.findById(2L)).thenReturn(Optional.of(salon));
    when(ninos.findById(3L)).thenReturn(Optional.of(adriel));
    when(asistencias.findByNinoIdAndFecha(3L, hoy)).thenReturn(Optional.of(existente));
    when(asistencias.save(any(Asistencia.class))).thenAnswer(inv -> inv.getArgument(0));

    var req = new RegistrarAsistenciaNinoRequest(3L, 2L, hoy, null, "MANANA", "TARDANZA");
    var resp = controller.registrarNino(req, principal);

    assertEquals(HttpStatus.OK, resp.getStatusCode());
    assertEquals(99L, resp.getBody().getId());
    assertEquals("TARDANZA", resp.getBody().getEstado());
    verify(auditoria).registrar("87654321", "asistencia", 99L, "UPDATE", "ASISTIO", "ninoId=3;estado=TARDANZA");
  }

  @Test
  @DisplayName("Casos D/F/G: docente no accede a otro salón y padre solo accede a sus propios hijos")
  void aislamientoDePermisosDocenteYPadre() {
    AccesoAcademico acceso = new AccesoAcademico(usuarios, salones, ninos);
    FamiliaController familia =
        new FamiliaController(acceso, ninos, salones, matriculas, asistencias, evaluaciones);

    Usuario docente = crearUsuario(2L, "87654321", "DOCENTE");
    Usuario otraDocente = crearUsuario(9L, "99887766", "DOCENTE");
    Usuario ashlee = crearUsuario(4L, "77722268", "PADRE");

    Salon salonAjeno = crearSalon(5L, "Aula Amarilla", 5, "TARDE", 15, otraDocente);
    Salon salonVerde = crearSalon(2L, "Aula Verde", 4, "MANANA", 15, docente);

    Nino adriel = new Nino();
    adriel.setId(3L);
    adriel.setDni("70001122");
    adriel.setNombres("Adriel");
    adriel.setApellidos("Castro");
    adriel.setApoderadoId(4L);
    adriel.setSalonId(2L);

    Nino otroNino = new Nino();
    otroNino.setId(99L);
    otroNino.setApoderadoId(3L);
    otroNino.setSalonId(5L);

    Principal pDocente = () -> "87654321";
    Principal pAshlee = () -> "77722268";

    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(docente));
    when(usuarios.findByDni("77722268")).thenReturn(Optional.of(ashlee));
    when(salones.findById(5L)).thenReturn(Optional.of(salonAjeno));
    when(salones.findById(2L)).thenReturn(Optional.of(salonVerde));
    when(ninos.findById(99L)).thenReturn(Optional.of(otroNino));
    when(ninos.findByApoderadoIdOrderByApellidosAscNombresAsc(4L)).thenReturn(List.of(adriel));
    when(matriculas.findTopByNinoIdOrderByAnioDesc(3L)).thenReturn(Optional.empty());

    // Docente intentando ver salón ajeno -> 403
    ResponseStatusException exDoc =
        assertThrows(ResponseStatusException.class, () -> acceso.exigirAccesoSalon(5L, pDocente));
    assertEquals(HttpStatus.FORBIDDEN, exDoc.getStatusCode());

    // Ashlee intentando consultar hijo ajeno -> 403
    ResponseStatusException exPadre =
        assertThrows(
            ResponseStatusException.class, () -> familia.listarAsistenciaHijo(99L, pAshlee));
    assertEquals(HttpStatus.FORBIDDEN, exPadre.getStatusCode());

    // Ashlee consultando sus propios hijos -> devuelve Adriel vinculado al Aula Verde
    var hijos = familia.listarMisHijos(pAshlee);
    assertEquals(1, hijos.size());
    assertEquals("Adriel", hijos.get(0).nombres());
    assertEquals("Aula Verde", hijos.get(0).salonNombre());
  }
}
