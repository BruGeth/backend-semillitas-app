package com.semillitas.backend.academico;

import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Reglas centralizadas de autorización académica según el usuario autenticado. */
@Component
public class AccesoAcademico {

  private final UsuarioRepository usuarios;
  private final SalonRepository salones;
  private final NinoRepository ninos;

  public AccesoAcademico(
      UsuarioRepository usuarios, SalonRepository salones, NinoRepository ninos) {
    this.usuarios = usuarios;
    this.salones = salones;
    this.ninos = ninos;
  }

  public Usuario usuarioActual(Principal principal) {
    if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no autenticado");
    }
    return usuarios
        .findByDni(principal.getName())
        .filter(Usuario::isActivo)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no autenticado"));
  }

  public boolean esDirectora(Usuario usuario) {
    return usuario.getRol() != null && "DIRECTORA".equals(usuario.getRol().getNombre());
  }

  public boolean esDocente(Usuario usuario) {
    return usuario.getRol() != null && "DOCENTE".equals(usuario.getRol().getNombre());
  }

  public boolean esPadre(Usuario usuario) {
    return usuario.getRol() != null && "PADRE".equals(usuario.getRol().getNombre());
  }

  public Salon exigirAccesoSalon(Long salonId, Principal principal) {
    Usuario actual = usuarioActual(principal);
    Salon salon =
        salones
            .findById(salonId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Salón no encontrado"));

    if (esDirectora(actual)) {
      return salon;
    }

    if (esDocente(actual)
        && salon.getDocente() != null
        && salon.getDocente().getId().equals(actual.getId())) {
      return salon;
    }

    throw new ResponseStatusException(
        HttpStatus.FORBIDDEN, "No tienes acceso al salón solicitado");
  }

  public Nino exigirAccesoNino(Long ninoId, Principal principal) {
    Usuario actual = usuarioActual(principal);
    Nino nino =
        ninos
            .findById(ninoId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niño no encontrado"));

    if (esDirectora(actual)) {
      return nino;
    }

    if (esDocente(actual)
        && nino.getSalonId() != null
        && salones.existsByIdAndDocenteId(nino.getSalonId(), actual.getId())) {
      return nino;
    }

    if (esPadre(actual) && nino.getApoderadoId().equals(actual.getId())) {
      return nino;
    }

    throw new ResponseStatusException(
        HttpStatus.FORBIDDEN, "No tienes acceso al estudiante solicitado");
  }

  public Nino exigirHijoPropio(Long ninoId, Principal principal) {
    Usuario actual = usuarioActual(principal);
    if (!esPadre(actual)) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Acceso exclusivo para apoderados");
    }
    Nino nino =
        ninos
            .findById(ninoId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Niño no encontrado"));

    if (!nino.getApoderadoId().equals(actual.getId())) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "No tienes acceso a información de otra familia");
    }

    return nino;
  }
}
