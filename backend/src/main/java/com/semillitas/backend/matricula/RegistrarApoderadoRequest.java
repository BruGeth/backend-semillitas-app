package com.semillitas.backend.matricula;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** DTO de entrada para registrar un nuevo apoderado (usuario con rol PADRE). */
public record RegistrarApoderadoRequest(
    @NotBlank(message = "El DNI del apoderado es obligatorio")
    @Pattern(regexp = "\\d{8}", message = "El DNI debe tener exactamente 8 dígitos numéricos")
    String dni,

    @NotBlank(message = "Los nombres son obligatorios")
    @Size(max = 80, message = "Los nombres no pueden exceder 80 caracteres")
    String nombres,

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 80, message = "Los apellidos no pueden exceder 80 caracteres")
    String apellidos,

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = "^[0-9+\\-\\s]{7,15}$", message = "El teléfono debe tener entre 7 y 15 caracteres válidos")
    String telefono,

    @NotBlank(message = "El correo electrónico es obligatorio")
    @Email(message = "El formato del correo electrónico no es válido")
    @Size(max = 120, message = "El correo electrónico no puede exceder 120 caracteres")
    String email,

    @NotBlank(message = "La dirección es obligatoria")
    @Size(max = 200, message = "La dirección no puede exceder 200 caracteres")
    String direccion,

    @Size(min = 6, max = 60, message = "La contraseña debe tener entre 6 y 60 caracteres")
    String password) {

  public RegistrarApoderadoRequest {
    dni = dni != null ? dni.trim() : null;
    nombres = nombres != null ? nombres.trim() : null;
    apellidos = apellidos != null ? apellidos.trim() : null;
    telefono = telefono != null ? telefono.trim() : null;
    email = email != null ? email.trim() : null;
    direccion = direccion != null ? direccion.trim() : null;
    password = (password == null || password.isBlank()) ? null : password;
  }
}
