package com.semillitas.backend.matricula;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matriculas")
public class MatriculaController {

  private final MatriculaService service;
  private final ApoderadoService apoderados;

  public MatriculaController(MatriculaService service, ApoderadoService apoderados) {
    this.service = service;
    this.apoderados = apoderados;
  }

  @PostMapping
  public ResponseEntity<?> preinscribir(@Valid @RequestBody PreinscripcionRequest req, Principal p) {
    Matricula m = service.preinscribir(req, p.getName());
    return ResponseEntity.status(201).body(Map.of("id", m.getId(), "codigo", m.getCodigo(), "estado", m.getEstado()));
  }

  @GetMapping("/ninos")
  public List<Nino> buscar(@RequestParam(defaultValue = "") String texto) {
    return service.buscarNinos(texto);
  }

  @GetMapping("/apoderados/{dni}")
  public ApoderadoResponse buscarApoderado(@PathVariable String dni) {
    return apoderados.buscarPorDni(dni);
  }

  @PostMapping("/apoderados")
  public ResponseEntity<ApoderadoResponse> registrarApoderado(
      @Valid @RequestBody RegistrarApoderadoRequest req, Principal p) {
    return ResponseEntity.status(201).body(apoderados.registrar(req, p.getName()));
  }
}
