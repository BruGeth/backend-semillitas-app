package com.semillitas.backend.matricula;

import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.RolRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Gestión de consulta y registro de apoderados (usuarios con rol PADRE) para matrículas. */
@Service
public class ApoderadoService {

  private static final String ROL_PADRE = "PADRE";
  private static final SecureRandom SECURE_RANDOM = new SecureRandom();

  private final UsuarioRepository usuarios;
  private final RolRepository roles;
  private final PasswordEncoder encoder;
  private final AuditoriaService auditoria;

  public ApoderadoService(
      UsuarioRepository usuarios,
      RolRepository roles,
      PasswordEncoder encoder,
      AuditoriaService auditoria) {
    this.usuarios = usuarios;
    this.roles = roles;
    this.encoder = encoder;
    this.auditoria = auditoria;
  }

  /** Busca un apoderado activo con rol PADRE por su DNI de 8 dígitos. */
  public ApoderadoResponse buscarPorDni(String dni) {
    String cleanDni = dni != null ? dni.trim() : "";
    if (!cleanDni.matches("\\d{8}")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El DNI debe tener 8 dígitos");
    }

    Usuario usuario = usuarios.findByDni(cleanDni)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Apoderado no registrado"));

    if (!ROL_PADRE.equals(usuario.getRol().getNombre())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "El DNI pertenece a un usuario que no tiene rol de apoderado");
    }

    return ApoderadoResponse.from(usuario);
  }

  /** Registra un nuevo apoderado con rol PADRE, contraseña cifrada con BCrypt y traza de auditoría. */
  @Transactional
  public ApoderadoResponse registrar(RegistrarApoderadoRequest req, String usuarioDni) {
    if (usuarios.existsByDni(req.dni())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese DNI");
    }

    Rol rolPadre = roles.findByNombre(ROL_PADRE)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR, "Rol PADRE no configurado"));

    String rawPassword = req.password() != null ? req.password() : generarClaveInterna();

    Usuario apoderado = new Usuario();
    apoderado.setDni(req.dni());
    apoderado.setNombres(req.nombres());
    apoderado.setApellidos(req.apellidos());
    apoderado.setTelefono(req.telefono());
    apoderado.setEmail(req.email());
    apoderado.setDireccion(req.direccion());
    apoderado.setRol(rolPadre);
    apoderado.setActivo(true);
    apoderado.setPasswordHash(encoder.encode(rawPassword));

    Usuario guardado = usuarios.save(apoderado);

    auditoria.registrar(
        usuarioDni,
        "usuario",
        guardado.getId(),
        "INSERT",
        null,
        "rol=" + ROL_PADRE + ";dni=" + guardado.getDni());

    return ApoderadoResponse.from(guardado);
  }

  private String generarClaveInterna() {
    byte[] bytes = new byte[18];
    SECURE_RANDOM.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
