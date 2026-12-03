package com.semillitas.backend.academico;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.semillitas.backend.asistencia.AsistenciaRepository;
import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.GlobalExceptionHandler;
import com.semillitas.backend.config.SecurityConfig;
import com.semillitas.backend.matricula.Matricula;
import com.semillitas.backend.matricula.MatriculaRepository;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonController;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.security.JwtFilter;
import com.semillitas.backend.security.JwtService;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({AcademicoController.class, FamiliaController.class, SalonController.class})
@Import({
  SecurityConfig.class,
  JwtFilter.class,
  JwtService.class,
  AccesoAcademico.class,
  GlobalExceptionHandler.class
})
@TestPropertySource(
    properties = {
      "app.jwt.secret=semillitas_test_jwt_secret_key_32chars_min!",
      "app.jwt.expiration-ms=3600000",
      "app.cors.allowed-origins=http://localhost:5173"
    })
class AcademicoFamiliaSecurityTest {

  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;

  @MockitoBean UsuarioRepository usuarios;
  @MockitoBean SalonRepository salones;
  @MockitoBean NinoRepository ninos;
  @MockitoBean MatriculaRepository matriculas;
  @MockitoBean EvaluacionRepository evaluaciones;
  @MockitoBean AsistenciaRepository asistencias;
  @MockitoBean AuditoriaService auditoria;

  private Usuario user(Long id, String dni, String rolNombre) {
    Rol r = new Rol();
    r.setNombre(rolNombre);
    Usuario u = new Usuario();
    u.setId(id);
    u.setDni(dni);
    u.setNombres("Usuario");
    u.setApellidos(rolNombre);
    u.setRol(r);
    u.setActivo(true);
    return u;
  }

  private Salon salon(Long id, int edad, int capacidad, Usuario docente) {
    Salon s = new Salon();
    s.setId(id);
    s.setNombre("Aula " + edad + " años");
    s.setEdad(edad);
    s.setTurno("MANANA");
    s.setCapacidad(capacidad);
    s.setDocente(docente);
    return s;
  }

  @Test
  @DisplayName("Asignar alumno rechaza con 409 si el salón alcanzó su capacidad máxima")
  void asignarSalonCapacidadLlenaResponde409() throws Exception {
    Usuario dir = user(1L, "12345678", "DIRECTORA");
    Salon s = salon(10L, 4, 2, null);
    Nino n = new Nino();
    n.setId(50L);
    n.setFechaNacimiento(LocalDate.now().minusYears(4));

    when(usuarios.findByDni("12345678")).thenReturn(Optional.of(dir));
    when(ninos.findById(50L)).thenReturn(Optional.of(n));
    when(salones.findById(10L)).thenReturn(Optional.of(s));
    when(ninos.countBySalonId(10L)).thenReturn(2L);
    when(matriculas.findTopByNinoIdOrderByAnioDesc(50L)).thenReturn(Optional.empty());

    String token = jwt.generar("12345678", "DIRECTORA");
    mvc.perform(
            patch("/api/academico/ninos/50/asignacion")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"salonId\": 10, \"estadoMatricula\": \"MATRICULADO\"}"))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("Asignar alumno rechaza con 400 si la edad no corresponde al salón")
  void asignarSalonEdadInvalidaResponde400() throws Exception {
    Usuario dir = user(1L, "12345678", "DIRECTORA");
    Salon s = salon(10L, 5, 25, null);
    Nino n = new Nino();
    n.setId(50L);
    n.setFechaNacimiento(LocalDate.now().minusYears(3));

    when(usuarios.findByDni("12345678")).thenReturn(Optional.of(dir));
    when(ninos.findById(50L)).thenReturn(Optional.of(n));
    when(salones.findById(10L)).thenReturn(Optional.of(s));
    when(ninos.countBySalonId(10L)).thenReturn(0L);
    when(matriculas.findTopByNinoIdOrderByAnioDesc(50L)).thenReturn(Optional.empty());

    String token = jwt.generar("12345678", "DIRECTORA");
    mvc.perform(
            patch("/api/academico/ninos/50/asignacion")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"salonId\": 10, \"estadoMatricula\": \"MATRICULADO\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Docente no puede crear ni editar salones (403) y solo lista los propios")
  void docenteSoloVeSusSalonesYNoEdita() throws Exception {
    Usuario doc = user(2L, "87654321", "DOCENTE");
    Salon s = salon(10L, 3, 25, doc);

    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(doc));
    when(salones.findByDocenteIdOrderByNombreAsc(2L)).thenReturn(List.of(s));

    String token = jwt.generar("87654321", "DOCENTE");
    mvc.perform(get("/api/salones").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(10));

    mvc.perform(
            post("/api/salones")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Aula X\",\"edad\":3,\"turno\":\"MANANA\",\"capacidad\":20}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Docente puede registrar evaluación de alumno en su salón (201) y es rechazado en salón ajeno (403)")
  void docenteEvaluaSoloSuSalon() throws Exception {
    Usuario doc = user(2L, "87654321", "DOCENTE");
    Nino mio = new Nino();
    mio.setId(50L);
    mio.setDni("70000001");
    mio.setNombres("Mateo");
    mio.setApellidos("Pérez");
    mio.setSalonId(10L);

    Nino ajeno = new Nino();
    ajeno.setId(51L);
    ajeno.setSalonId(99L);

    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(doc));
    when(ninos.findById(50L)).thenReturn(Optional.of(mio));
    when(ninos.findById(51L)).thenReturn(Optional.of(ajeno));
    when(salones.existsByIdAndDocenteId(10L, 2L)).thenReturn(true);
    when(salones.existsByIdAndDocenteId(99L, 2L)).thenReturn(false);
    when(evaluaciones.findByNinoIdAndAreaAndPeriodo(50L, "Cognitivo", "I Bimestre"))
        .thenReturn(Optional.empty());
    when(evaluaciones.save(any(Evaluacion.class)))
        .thenAnswer(
            inv -> {
              Evaluacion e = inv.getArgument(0);
              e.setId(77L);
              return e;
            });

    String token = jwt.generar("87654321", "DOCENTE");

    mvc.perform(
            post("/api/academico/evaluaciones")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"ninoId\":50,\"area\":\"Cognitivo\",\"periodo\":\"I Bimestre\",\"calificacion\":\"AD\",\"conclusion\":\"Excelente\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.calificacion").value("AD"));

    mvc.perform(
            post("/api/academico/evaluaciones")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"ninoId\":51,\"area\":\"Cognitivo\",\"periodo\":\"I Bimestre\",\"calificacion\":\"A\",\"conclusion\":\"Ok\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Apoderado consulta solo a sus hijos y es bloqueado con 403 al consultar otro niño")
  void apoderadoConsultaSoloHijosPropios() throws Exception {
    Usuario padre = user(5L, "11223344", "PADRE");
    Usuario doc = user(2L, "87654321", "DOCENTE");
    Salon s = salon(10L, 3, 25, doc);

    Nino hijo = new Nino();
    hijo.setId(100L);
    hijo.setDni("70123456");
    hijo.setNombres("Mateo");
    hijo.setApellidos("Pérez");
    hijo.setFechaNacimiento(LocalDate.of(2023, 5, 10));
    hijo.setSalonId(10L);
    hijo.setApoderadoId(5L);

    Nino ajeno = new Nino();
    ajeno.setId(101L);
    ajeno.setApoderadoId(99L);

    Matricula mat = new Matricula();
    mat.setCodigo("MAT-2026-00001");
    mat.setEstado("MATRICULADO");

    when(usuarios.findByDni("11223344")).thenReturn(Optional.of(padre));
    when(ninos.findByApoderadoIdOrderByApellidosAscNombresAsc(5L)).thenReturn(List.of(hijo));
    when(salones.findById(10L)).thenReturn(Optional.of(s));
    when(matriculas.findTopByNinoIdOrderByAnioDesc(100L)).thenReturn(Optional.of(mat));
    when(ninos.findById(100L)).thenReturn(Optional.of(hijo));
    when(ninos.findById(101L)).thenReturn(Optional.of(ajeno));
    when(evaluaciones.findByNinoIdOrderByFechaDescIdDesc(100L)).thenReturn(List.of());

    String token = jwt.generar("11223344", "PADRE");

    mvc.perform(get("/api/familia/hijos").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].dni").value("70123456"))
        .andExpect(jsonPath("$[0].salonNombre").value("Aula 3 años"))
        .andExpect(jsonPath("$[0].matriculaEstado").value("MATRICULADO"));

    mvc.perform(get("/api/familia/hijos/100/evaluaciones").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk());

    mvc.perform(get("/api/familia/hijos/101/evaluaciones").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }
}
