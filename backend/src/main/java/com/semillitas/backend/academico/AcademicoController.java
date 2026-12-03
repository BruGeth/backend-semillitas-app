package com.semillitas.backend.academico;

import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.matricula.Matricula;
import com.semillitas.backend.matricula.MatriculaRepository;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/academico")
public class AcademicoController {

  private final AccesoAcademico acceso;
  private final UsuarioRepository usuarios;
  private final SalonRepository salones;
  private final NinoRepository ninos;
  private final MatriculaRepository matriculas;
  private final EvaluacionRepository evaluaciones;
  private final AuditoriaService auditoria;

  public AcademicoController(
      AccesoAcademico acceso,
      UsuarioRepository usuarios,
      SalonRepository salones,
      NinoRepository ninos,
      MatriculaRepository matriculas,
      EvaluacionRepository evaluaciones,
      AuditoriaService auditoria) {
    this.acceso = acceso;
    this.usuarios = usuarios;
    this.salones = salones;
    this.ninos = ninos;
    this.matriculas = matriculas;
    this.evaluaciones = evaluaciones;
    this.auditoria = auditoria;
  }

  public record DocenteResumen(
      Long id,
      String dni,
      String nombres,
      String apellidos,
      String email,
      String telefono,
      String seccion) {}

  public record NinoAcademicoResponse(
      Long id,
      String dni,
      String nombres,
      String apellidos,
      LocalDate fechaNacimiento,
      Long salonId,
      String salonNombre,
      String salonTurno,
      Long apoderadoId,
      String apoderadoNombre,
      String apoderadoDni,
      String apoderadoTelefono,
      String matriculaCodigo,
      String matriculaEstado) {}

  public record AsignarSalonRequest(
      Long salonId,
      @Pattern(
              regexp = "PREINSCRITO|MATRICULADO|TRASLADADO|RETIRADO",
              message = "Estado de matrícula inválido")
          String estadoMatricula) {}

  public record EvaluacionRequest(
      @NotNull(message = "El estudiante es obligatorio") Long ninoId,
      @NotBlank(message = "El área es obligatoria") @Size(max = 50) String area,
      @NotBlank(message = "El periodo es obligatorio") @Size(max = 20) String periodo,
      @NotBlank(message = "La calificación es obligatoria")
          @Pattern(regexp = "AD|A|B|C", message = "La calificación debe ser AD, A, B o C")
          String calificacion,
      @Size(max = 2000, message = "La conclusión no puede exceder 2000 caracteres")
          String conclusion) {}

  public record ActualizarEvaluacionRequest(
      @NotBlank(message = "La calificación es obligatoria")
          @Pattern(regexp = "AD|A|B|C", message = "La calificación debe ser AD, A, B o C")
          String calificacion,
      @Size(max = 2000, message = "La conclusión no puede exceder 2000 caracteres")
          String conclusion) {}

  public record EvaluacionResponse(
      Long id,
      Long ninoId,
      String ninoNombre,
      String ninoDni,
      Long docenteId,
      String docenteNombre,
      String area,
      String periodo,
      String calificacion,
      String conclusion,
      LocalDate fecha) {

    public static EvaluacionResponse from(Evaluacion e) {
      return new EvaluacionResponse(
          e.getId(),
          e.getNino().getId(),
          e.getNino().getNombres() + " " + e.getNino().getApellidos(),
          e.getNino().getDni(),
          e.getDocente().getId(),
          e.getDocente().nombreCompleto(),
          e.getArea(),
          e.getPeriodo(),
          e.getCalificacion(),
          e.getConclusion(),
          e.getFecha());
    }
  }

  @GetMapping("/docentes")
  public List<DocenteResumen> listarDocentes() {
    return usuarios.findByRolNombreAndActivoTrueOrderByApellidosAscNombresAsc("DOCENTE").stream()
        .map(
            d ->
                new DocenteResumen(
                    d.getId(),
                    d.getDni(),
                    d.getNombres(),
                    d.getApellidos(),
                    d.getEmail(),
                    d.getTelefono(),
                    d.getSeccion()))
        .toList();
  }

  @GetMapping("/salones/{salonId}/ninos")
  public List<NinoAcademicoResponse> listarNinosPorSalon(
      @PathVariable Long salonId, Principal principal) {
    Salon salon = acceso.exigirAccesoSalon(salonId, principal);
    return ninos.findBySalonIdOrderByApellidosAscNombresAsc(salon.getId()).stream()
        .map(n -> mapNino(n, salon))
        .toList();
  }

  @GetMapping("/ninos/{ninoId}")
  public NinoAcademicoResponse obtenerDetalleNino(@PathVariable Long ninoId) {
    Nino nino =
        ninos
            .findById(ninoId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niño no encontrado"));
    Salon salon = nino.getSalonId() != null ? salones.findById(nino.getSalonId()).orElse(null) : null;
    return mapNino(nino, salon);
  }

  @PatchMapping("/ninos/{ninoId}/asignacion")
  @Transactional
  public NinoAcademicoResponse asignarSalonYEstado(
      @PathVariable Long ninoId,
      @Valid @RequestBody AsignarSalonRequest req,
      Principal principal) {
    Usuario directora = acceso.usuarioActual(principal);
    Nino nino =
        ninos
            .findById(ninoId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niño no encontrado"));

    Matricula matricula = matriculas.findTopByNinoIdOrderByAnioDesc(nino.getId()).orElse(null);
    String estadoObjetivo =
        req.estadoMatricula() != null
            ? req.estadoMatricula()
            : (matricula != null ? matricula.getEstado() : "MATRICULADO");

    if (req.salonId() != null
        && ("RETIRADO".equals(estadoObjetivo) || "TRASLADADO".equals(estadoObjetivo))) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "No se puede asignar salón a un estudiante con estado " + estadoObjetivo);
    }

    Long salonAnteriorId = nino.getSalonId();
    Salon salonDestino = null;

    if (req.salonId() != null) {
      salonDestino =
          salones
              .findById(req.salonId())
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Salón no encontrado"));

      if (!salonDestino.getId().equals(salonAnteriorId)) {
        long ocupados = ninos.countBySalonId(salonDestino.getId());
        if (ocupados >= salonDestino.getCapacidad()) {
          throw new ResponseStatusException(
              HttpStatus.CONFLICT,
              "El salón alcanzó su capacidad máxima (" + salonDestino.getCapacidad() + " alumnos)");
        }
      }

      int edadNino = Period.between(nino.getFechaNacimiento(), RelojLima.hoy()).getYears();
      if (edadNino < 3 || edadNino > 5 || edadNino != salonDestino.getEdad()) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "La edad del estudiante ("
                + edadNino
                + " años) no coincide con el salón ("
                + salonDestino.getEdad()
                + " años)");
      }

      nino.setSalonId(salonDestino.getId());
    } else {
      nino.setSalonId(null);
    }

    Nino guardado = ninos.save(nino);

    if (matricula != null && req.estadoMatricula() != null) {
      String estadoPrevio = matricula.getEstado();
      matricula.setEstado(req.estadoMatricula());
      matriculas.save(matricula);
      auditoria.registrar(
          directora.getDni(),
          "matricula",
          matricula.getId(),
          "UPDATE",
          "estado=" + estadoPrevio,
          "estado=" + matricula.getEstado());
    }

    auditoria.registrar(
        directora.getDni(),
        "nino",
        guardado.getId(),
        "UPDATE",
        "salonId=" + salonAnteriorId,
        "salonId=" + guardado.getSalonId());

    return mapNino(guardado, salonDestino);
  }

  @GetMapping("/evaluaciones")
  public List<EvaluacionResponse> listarEvaluaciones(
      @RequestParam Long salonId,
      @RequestParam(required = false) String area,
      @RequestParam(required = false) String periodo,
      Principal principal) {
    acceso.exigirAccesoSalon(salonId, principal);
    List<Evaluacion> lista =
        (area != null && !area.isBlank() && periodo != null && !periodo.isBlank())
            ? evaluaciones.findByNinoSalonIdAndAreaAndPeriodoOrderByNinoApellidosAscNinoNombresAsc(
                salonId, area.trim(), periodo.trim())
            : evaluaciones.findByNinoSalonIdOrderByFechaDescIdDesc(salonId);

    return lista.stream().map(EvaluacionResponse::from).toList();
  }

  @PostMapping("/evaluaciones")
  @Transactional
  public ResponseEntity<EvaluacionResponse> registrarEvaluacion(
      @Valid @RequestBody EvaluacionRequest req, Principal principal) {
    Usuario docente = acceso.usuarioActual(principal);
    Nino nino = acceso.exigirAccesoNino(req.ninoId(), principal);
    if (nino.getSalonId() == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "El estudiante debe tener un salón asignado antes de evaluarlo");
    }

    String area = req.area().trim();
    String periodo = req.periodo().trim();
    Evaluacion ev =
        evaluaciones.findByNinoIdAndAreaAndPeriodo(nino.getId(), area, periodo).orElse(null);

    boolean esNuevo = ev == null;
    String anterior = esNuevo ? null : "calificacion=" + ev.getCalificacion();
    if (esNuevo) {
      ev = new Evaluacion();
      ev.setNino(nino);
      ev.setArea(area);
      ev.setPeriodo(periodo);
    }

    ev.setDocente(docente);
    ev.setCalificacion(req.calificacion());
    ev.setConclusion(req.conclusion() != null ? req.conclusion().trim() : null);
    ev.setFecha(RelojLima.hoy());

    Evaluacion guardada = evaluaciones.save(ev);

    auditoria.registrar(
        docente.getDni(),
        "evaluacion",
        guardada.getId(),
        esNuevo ? "INSERT" : "UPDATE",
        anterior,
        "ninoId="
            + nino.getId()
            + ";area="
            + area
            + ";periodo="
            + periodo
            + ";calificacion="
            + guardada.getCalificacion());

    return ResponseEntity.status(esNuevo ? HttpStatus.CREATED : HttpStatus.OK)
        .body(EvaluacionResponse.from(guardada));
  }

  @PutMapping("/evaluaciones/{id}")
  @Transactional
  public EvaluacionResponse actualizarEvaluacion(
      @PathVariable Long id,
      @Valid @RequestBody ActualizarEvaluacionRequest req,
      Principal principal) {
    Usuario docente = acceso.usuarioActual(principal);
    Evaluacion ev =
        evaluaciones
            .findById(id)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Evaluación no encontrada"));

    acceso.exigirAccesoNino(ev.getNino().getId(), principal);

    String anterior = "calificacion=" + ev.getCalificacion();
    ev.setDocente(docente);
    ev.setCalificacion(req.calificacion());
    ev.setConclusion(req.conclusion() != null ? req.conclusion().trim() : null);
    ev.setFecha(RelojLima.hoy());

    Evaluacion guardada = evaluaciones.save(ev);
    auditoria.registrar(
        docente.getDni(),
        "evaluacion",
        guardada.getId(),
        "UPDATE",
        anterior,
        "calificacion=" + guardada.getCalificacion());

    return EvaluacionResponse.from(guardada);
  }

  private NinoAcademicoResponse mapNino(Nino nino, Salon salon) {
    Usuario apoderado = usuarios.findById(nino.getApoderadoId()).orElse(null);
    Matricula matricula = matriculas.findTopByNinoIdOrderByAnioDesc(nino.getId()).orElse(null);
    return new NinoAcademicoResponse(
        nino.getId(),
        nino.getDni(),
        nino.getNombres(),
        nino.getApellidos(),
        nino.getFechaNacimiento(),
        salon != null ? salon.getId() : nino.getSalonId(),
        salon != null ? salon.getNombre() : null,
        salon != null ? salon.getTurno() : null,
        nino.getApoderadoId(),
        apoderado != null ? apoderado.nombreCompleto() : null,
        apoderado != null ? apoderado.getDni() : null,
        apoderado != null ? apoderado.getTelefono() : null,
        matricula != null ? matricula.getCodigo() : null,
        matricula != null ? matricula.getEstado() : null);
  }
}
