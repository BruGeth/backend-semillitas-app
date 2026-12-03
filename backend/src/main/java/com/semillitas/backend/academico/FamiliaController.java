package com.semillitas.backend.academico;

import com.semillitas.backend.asistencia.Asistencia;
import com.semillitas.backend.asistencia.AsistenciaRepository;
import com.semillitas.backend.matricula.Matricula;
import com.semillitas.backend.matricula.MatriculaRepository;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Usuario;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/familia")
public class FamiliaController {

  private final AccesoAcademico acceso;
  private final NinoRepository ninos;
  private final SalonRepository salones;
  private final MatriculaRepository matriculas;
  private final AsistenciaRepository asistencias;
  private final EvaluacionRepository evaluaciones;

  public FamiliaController(
      AccesoAcademico acceso,
      NinoRepository ninos,
      SalonRepository salones,
      MatriculaRepository matriculas,
      AsistenciaRepository asistencias,
      EvaluacionRepository evaluaciones) {
    this.acceso = acceso;
    this.ninos = ninos;
    this.salones = salones;
    this.matriculas = matriculas;
    this.asistencias = asistencias;
    this.evaluaciones = evaluaciones;
  }

  public record HijoFamiliaResponse(
      Long id,
      String dni,
      String nombres,
      String apellidos,
      LocalDate fechaNacimiento,
      Long salonId,
      String salonNombre,
      Integer salonEdad,
      String salonTurno,
      String docenteNombre,
      String docenteEmail,
      String docenteTelefono,
      String matriculaCodigo,
      String matriculaEstado) {}

  public record AsistenciaFamiliaResponse(
      Long id, LocalDate fecha, LocalTime hora, String turno, String estado, String salonNombre) {

    public static AsistenciaFamiliaResponse from(Asistencia a) {
      return new AsistenciaFamiliaResponse(
          a.getId(),
          a.getFecha(),
          a.getHora(),
          a.getTurno(),
          a.getEstado(),
          a.getSalon() != null ? a.getSalon().getNombre() : null);
    }
  }

  @GetMapping("/hijos")
  public List<HijoFamiliaResponse> listarMisHijos(Principal principal) {
    Usuario padre = acceso.usuarioActual(principal);
    if (!acceso.esPadre(padre)) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso exclusivo para apoderados");
    }

    return ninos.findByApoderadoIdOrderByApellidosAscNombresAsc(padre.getId()).stream()
        .map(this::mapHijo)
        .toList();
  }

  @GetMapping("/hijos/{ninoId}/asistencias")
  public List<AsistenciaFamiliaResponse> listarAsistenciaHijo(
      @PathVariable Long ninoId, Principal principal) {
    Nino hijo = acceso.exigirHijoPropio(ninoId, principal);
    return asistencias.findByNinoIdOrderByFechaDesc(hijo.getId()).stream()
        .map(AsistenciaFamiliaResponse::from)
        .toList();
  }

  @GetMapping("/hijos/{ninoId}/evaluaciones")
  public List<AcademicoController.EvaluacionResponse> listarEvaluacionesHijo(
      @PathVariable Long ninoId, Principal principal) {
    Nino hijo = acceso.exigirHijoPropio(ninoId, principal);
    return evaluaciones.findByNinoIdOrderByFechaDescIdDesc(hijo.getId()).stream()
        .map(AcademicoController.EvaluacionResponse::from)
        .toList();
  }

  private HijoFamiliaResponse mapHijo(Nino nino) {
    Salon salon = nino.getSalonId() != null ? salones.findById(nino.getSalonId()).orElse(null) : null;
    Usuario docente = salon != null ? salon.getDocente() : null;
    Matricula matricula = matriculas.findTopByNinoIdOrderByAnioDesc(nino.getId()).orElse(null);

    return new HijoFamiliaResponse(
        nino.getId(),
        nino.getDni(),
        nino.getNombres(),
        nino.getApellidos(),
        nino.getFechaNacimiento(),
        salon != null ? salon.getId() : null,
        salon != null ? salon.getNombre() : null,
        salon != null ? salon.getEdad() : null,
        salon != null ? salon.getTurno() : null,
        docente != null ? docente.nombreCompleto() : null,
        docente != null ? docente.getEmail() : null,
        docente != null ? docente.getTelefono() : null,
        matricula != null ? matricula.getCodigo() : null,
        matricula != null ? matricula.getEstado() : null);
  }
}
