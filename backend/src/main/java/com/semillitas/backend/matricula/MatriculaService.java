package com.semillitas.backend.matricula;

import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonReglas;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MatriculaService {

  private final NinoRepository ninos;
  private final MatriculaRepository matriculas;
  private final UsuarioRepository usuarios;
  private final AuditoriaService auditoria;
  private final SalonRepository salones;

  public MatriculaService(NinoRepository ninos, MatriculaRepository matriculas,
                          UsuarioRepository usuarios, AuditoriaService auditoria) {
    this(ninos, matriculas, usuarios, auditoria, null);
  }

  @Autowired
  public MatriculaService(NinoRepository ninos, MatriculaRepository matriculas,
                          UsuarioRepository usuarios, AuditoriaService auditoria,
                          SalonRepository salones) {
    this.ninos = ninos;
    this.matriculas = matriculas;
    this.usuarios = usuarios;
    this.auditoria = auditoria;
    this.salones = salones;
  }

  @Transactional
  public Matricula preinscribir(PreinscripcionRequest r, String usuarioDni) {
    Usuario apoderado = usuarios.findByDni(r.dniApoderado())
        .filter(u -> "PADRE".equals(u.getRol().getNombre()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Apoderado no registrado"));
    if (ninos.findByDni(r.dniNino()).isPresent())
      throw new ResponseStatusException(HttpStatus.CONFLICT, "El niño ya está registrado");

    Salon salon = null;
    if (r.salonId() != null) {
      if (salones == null) {
        throw new IllegalStateException("SalonRepository requerido para asignar salón en preinscripción");
      }
      salon = salones.findById(r.salonId())
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Salón no encontrado"));
      SalonReglas.validarCupoDisponible(salon, ninos.countBySalonId(salon.getId()));
      SalonReglas.validarEdadParaSalon(r.fechaNacimiento(), salon);
    }

    Nino n = new Nino();
    n.setDni(r.dniNino()); n.setNombres(r.nombres()); n.setApellidos(r.apellidos());
    n.setFechaNacimiento(r.fechaNacimiento()); n.setApoderadoId(apoderado.getId());
    if (salon != null) {
      n.setSalonId(salon.getId());
    }
    n = ninos.save(n);

    Matricula m = new Matricula();
    m.setNinoId(n.getId()); m.setAnio(RelojLima.anioActual());
    if (salon != null) {
      m.setEstado("MATRICULADO");
    }
    m = matriculas.save(m);
    m.setCodigo("MAT-" + m.getAnio() + "-" + String.format("%05d", m.getId()));
    m = matriculas.save(m);

    String detalle = "codigo=" + m.getCodigo() + ";estado=" + m.getEstado() + ";ninoId=" + n.getId()
        + (salon != null ? ";salonId=" + salon.getId() : "");
    auditoria.registrar(usuarioDni, "matricula", m.getId(), "INSERT", null, detalle);
    return m;
  }

  public List<Nino> buscarNinos(String texto) { return ninos.buscar(texto); }
}
