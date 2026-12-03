package com.semillitas.backend.matricula;

import com.semillitas.backend.usuario.Usuario;

/** DTO seguro de respuesta para apoderados (sin exponer passwordHash ni datos internos). */
public record ApoderadoResponse(
    Long id,
    String dni,
    String nombres,
    String apellidos,
    String telefono,
    String email,
    String direccion,
    boolean activo) {

  public static ApoderadoResponse from(Usuario u) {
    return new ApoderadoResponse(
        u.getId(),
        u.getDni(),
        u.getNombres(),
        u.getApellidos(),
        u.getTelefono(),
        u.getEmail(),
        u.getDireccion(),
        u.isActivo());
  }
}
