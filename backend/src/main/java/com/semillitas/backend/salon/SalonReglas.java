package com.semillitas.backend.salon;

import com.semillitas.backend.common.RelojLima;
import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class SalonReglas {

  private SalonReglas() {}

  public static void validarCupoDisponible(Salon salon, long ocupados) {
    if (ocupados >= salon.getCapacidad()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "El salón alcanzó su capacidad máxima (" + salon.getCapacidad() + " alumnos)");
    }
  }

  public static void validarEdadParaSalon(LocalDate fechaNacimiento, Salon salon) {
    if (fechaNacimiento == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "La fecha de nacimiento es obligatoria para asignar salón");
    }
    int edadNino = Period.between(fechaNacimiento, RelojLima.hoy()).getYears();
    if (edadNino < 3 || edadNino > 5 || !Objects.equals(edadNino, salon.getEdad())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "La edad del estudiante ("
              + edadNino
              + " años) no coincide con el salón ("
              + salon.getEdad()
              + " años)");
    }
  }
}
