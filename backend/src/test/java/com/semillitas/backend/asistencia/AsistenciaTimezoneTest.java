package com.semillitas.backend.asistencia;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.semillitas.backend.academico.AccesoAcademico;
import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.common.RelojLima;
import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.security.Principal;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.TimeZone;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AsistenciaTimezoneTest {

  @Mock AsistenciaRepository asistencias;
  @Mock AsistenciaDocenteRepository asistenciasDocente;
  @Mock NinoRepository ninos;
  @Mock UsuarioRepository usuarios;
  @Mock AccesoAcademico acceso;
  @Mock AuditoriaService auditoria;

  @Test
  @DisplayName("Registrar asistencia sin hora explícita usa America/Lima aunque la JVM esté en UTC")
  void registrarAsistenciaUsaAmericaLimaAunqueJvmSeaUtc() {
    TimeZone original = TimeZone.getDefault();
    try {
      TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.UTC));

      AsistenciaController controller =
          new AsistenciaController(
              asistencias, asistenciasDocente, ninos, usuarios, acceso, auditoria);

      Rol rolDoc = new Rol();
      rolDoc.setNombre("DOCENTE");
      Usuario docente = new Usuario();
      docente.setId(2L);
      docente.setDni("87654321");
      docente.setRol(rolDoc);

      Salon salon = new Salon();
      salon.setId(2L);
      salon.setDocente(docente);

      Nino adriel = new Nino();
      adriel.setId(3L);
      adriel.setSalonId(2L);

      Principal principal = () -> "87654321";
      when(acceso.usuarioActual(principal)).thenReturn(docente);
      when(acceso.exigirAccesoSalon(2L, principal)).thenReturn(salon);
      when(ninos.findById(3L)).thenReturn(Optional.of(adriel));
      when(asistencias.findByNinoIdAndFecha(3L, RelojLima.hoy())).thenReturn(Optional.empty());
      when(asistencias.save(any(Asistencia.class))).thenAnswer(inv -> {
        Asistencia a = inv.getArgument(0);
        a.setId(2L);
        return a;
      });

      var req =
          new RegistrarAsistenciaNinoRequest(3L, 2L, RelojLima.hoy(), null, "MANANA", "ASISTIO");
      var resp = controller.registrarNino(req, principal);

      LocalTime horaGuardada = resp.getBody().getHora();
      LocalTime esperadaLima = RelojLima.horaActual();
      long diffMin = Math.abs(ChronoUnit.MINUTES.between(esperadaLima, horaGuardada));

      assertTrue(
          diffMin <= 1,
          "La hora guardada (" + horaGuardada + ") debe corresponder a America/Lima (" + esperadaLima + ")");
    } finally {
      TimeZone.setDefault(original);
    }
  }
}
