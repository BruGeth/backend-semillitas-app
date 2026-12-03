package com.semillitas.backend.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Year;
import java.time.ZoneId;

/** Fuente única de fecha y hora oficial del sistema en zona America/Lima (UTC-5). */
public final class RelojLima {

  public static final ZoneId ZONA = ZoneId.of("America/Lima");

  private RelojLima() {}

  public static LocalDate hoy() {
    return LocalDate.now(ZONA);
  }

  public static LocalTime horaActual() {
    return LocalTime.now(ZONA);
  }

  public static LocalDateTime ahora() {
    return LocalDateTime.now(ZONA);
  }

  public static int anioActual() {
    return Year.now(ZONA).getValue();
  }
}
