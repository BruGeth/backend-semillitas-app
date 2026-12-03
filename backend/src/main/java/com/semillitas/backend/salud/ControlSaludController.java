package com.semillitas.backend.salud;

import com.semillitas.backend.academico.AccesoAcademico;
import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Usuario;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/salud")
public class ControlSaludController {

  private final ControlSaludRepository saludRepo;
  private final SalonRepository salones;
  private final AccesoAcademico acceso;
  private final AuditoriaService auditoria;

  public ControlSaludController(
      ControlSaludRepository saludRepo,
      SalonRepository salones,
      AccesoAcademico acceso,
      AuditoriaService auditoria) {
    this.saludRepo = saludRepo;
    this.salones = salones;
    this.acceso = acceso;
    this.auditoria = auditoria;
  }

  @PostMapping
  public ResponseEntity<ControlSalud> registrar(
      @Valid @RequestBody RegistrarControlSaludRequest req, Principal principal) {
    Nino nino = acceso.exigirAccesoNino(req.ninoId(), principal);

    ControlSalud cs = new ControlSalud();
    cs.setNino(nino);
    cs.setTipo(req.tipo());
    cs.setFecha(req.fecha());
    cs.setPesoKg(req.pesoKg());
    cs.setTallaCm(req.tallaCm());
    cs.setProximaFecha(req.proximaFecha());
    cs.setAlerta(req.alerta() != null ? req.alerta() : false);
    cs.setObservacion(req.observacion());

    ControlSalud guardado = saludRepo.save(cs);

    String usuario = principal != null ? principal.getName() : "SISTEMA";
    auditoria.registrar(
        usuario,
        "control_salud",
        guardado.getId(),
        "INSERT",
        null,
        "ninoId=" + nino.getId() + ";tipo=" + guardado.getTipo() + ";alerta=" + guardado.getAlerta());

    return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
  }

  @GetMapping("/nino/{ninoId}")
  public List<ControlSalud> listarPorNino(@PathVariable Long ninoId, Principal principal) {
    acceso.exigirAccesoNino(ninoId, principal);
    return saludRepo.findByNinoIdOrderByFechaDesc(ninoId);
  }

  @GetMapping("/alertas")
  public List<ControlSalud> listarAlertas(Principal principal) {
    return filtrarSegunRol(saludRepo.findByAlertaTrueOrderByFechaDesc(), principal);
  }

  @GetMapping("/proximos")
  public List<ControlSalud> listarProximos(
      @RequestParam(defaultValue = "30") int dias, Principal principal) {
    LocalDate hoy = RelojLima.hoy();
    LocalDate limite = hoy.plusDays(dias);
    return filtrarSegunRol(
        saludRepo.findByProximaFechaBetweenOrderByProximaFechaAsc(hoy, limite), principal);
  }

  private List<ControlSalud> filtrarSegunRol(List<ControlSalud> lista, Principal principal) {
    Usuario actual = acceso.usuarioActual(principal);
    if (acceso.esDirectora(actual)) {
      return lista;
    }
    Set<Long> salonesDocente =
        salones.findByDocenteId(actual.getId()).stream()
            .map(Salon::getId)
            .collect(Collectors.toSet());
    return lista.stream()
        .filter(cs -> cs.getNino().getSalonId() != null && salonesDocente.contains(cs.getNino().getSalonId()))
        .toList();
  }
}

