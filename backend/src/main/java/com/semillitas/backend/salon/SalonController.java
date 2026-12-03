package com.semillitas.backend.salon;

import com.semillitas.backend.academico.AccesoAcademico;
import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/salones")
public class SalonController {

  private final SalonRepository salones;
  private final UsuarioRepository usuarios;
  private final NinoRepository ninos;
  private final AccesoAcademico acceso;
  private final AuditoriaService auditoria;

  public SalonController(
      SalonRepository salones,
      UsuarioRepository usuarios,
      NinoRepository ninos,
      AccesoAcademico acceso,
      AuditoriaService auditoria) {
    this.salones = salones;
    this.usuarios = usuarios;
    this.ninos = ninos;
    this.acceso = acceso;
    this.auditoria = auditoria;
  }

  @GetMapping
  public List<Salon> listar(Principal principal) {
    Usuario actual = acceso.usuarioActual(principal);
    if (acceso.esDirectora(actual)) {
      return salones.findAll();
    }
    return salones.findByDocenteIdOrderByNombreAsc(actual.getId());
  }

  @GetMapping("/{id}")
  public Salon obtenerPorId(@PathVariable Long id, Principal principal) {
    return acceso.exigirAccesoSalon(id, principal);
  }

  @PostMapping
  public ResponseEntity<Salon> crear(@Valid @RequestBody SalonRequest req, Principal principal) {
    Usuario docente = resolverDocente(req.docenteId());
    Salon s = new Salon();
    s.setNombre(req.nombre().trim());
    s.setEdad(req.edad());
    s.setTurno(req.turno());
    s.setCapacidad(req.capacidad());
    s.setDocente(docente);
    Salon guardado = salones.save(s);

    auditoria.registrar(
        principal != null ? principal.getName() : "SISTEMA",
        "salon",
        guardado.getId(),
        "INSERT",
        null,
        "nombre=" + guardado.getNombre() + ";capacidad=" + guardado.getCapacidad());

    return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
  }

  @PutMapping("/{id}")
  public Salon actualizar(
      @PathVariable Long id, @Valid @RequestBody SalonRequest req, Principal principal) {
    Salon s =
        salones
            .findById(id)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Salón no encontrado"));

    long ocupados = ninos.countBySalonId(id);
    if (req.capacidad() < ocupados) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "La capacidad no puede ser menor a los alumnos asignados actualmente (" + ocupados + ")");
    }

    Usuario docente = resolverDocente(req.docenteId());
    String anterior =
        "nombre="
            + s.getNombre()
            + ";edad="
            + s.getEdad()
            + ";turno="
            + s.getTurno()
            + ";capacidad="
            + s.getCapacidad();

    s.setNombre(req.nombre().trim());
    s.setEdad(req.edad());
    s.setTurno(req.turno());
    s.setCapacidad(req.capacidad());
    s.setDocente(docente);

    Salon guardado = salones.save(s);
    auditoria.registrar(
        principal != null ? principal.getName() : "SISTEMA",
        "salon",
        guardado.getId(),
        "UPDATE",
        anterior,
        "nombre="
            + guardado.getNombre()
            + ";edad="
            + guardado.getEdad()
            + ";turno="
            + guardado.getTurno()
            + ";capacidad="
            + guardado.getCapacidad());

    return guardado;
  }

  private Usuario resolverDocente(Long docenteId) {
    if (docenteId == null) return null;
    Usuario docente =
        usuarios
            .findById(docenteId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Docente no encontrado"));
    if (!acceso.esDocente(docente)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "El usuario seleccionado no tiene rol DOCENTE");
    }
    return docente;
  }
}

