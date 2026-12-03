package com.semillitas.backend.academico;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.semillitas.backend.matricula.Nino;
import com.semillitas.backend.matricula.NinoRepository;
import com.semillitas.backend.salon.Salon;
import com.semillitas.backend.salon.SalonRepository;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.security.Principal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AccesoAcademicoTest {

  @Mock UsuarioRepository usuarios;
  @Mock SalonRepository salones;
  @Mock NinoRepository ninos;

  AccesoAcademico acceso;

  @BeforeEach
  void setUp() {
    acceso = new AccesoAcademico(usuarios, salones, ninos);
  }

  private Usuario usuario(Long id, String dni, String rolNombre) {
    Rol r = new Rol();
    r.setNombre(rolNombre);
    Usuario u = new Usuario();
    u.setId(id);
    u.setDni(dni);
    u.setNombres("Test");
    u.setApellidos(rolNombre);
    u.setRol(r);
    u.setActivo(true);
    return u;
  }

  private Principal principal(String dni) {
    return () -> dni;
  }

  @Test
  @DisplayName("Directora accede a cualquier salón y cualquier niño")
  void directoraAccedeATodo() {
    Usuario dir = usuario(1L, "12345678", "DIRECTORA");
    Salon s = new Salon();
    s.setId(10L);
    Nino n = new Nino();
    n.setId(20L);
    n.setApoderadoId(99L);

    when(usuarios.findByDni("12345678")).thenReturn(Optional.of(dir));
    when(salones.findById(10L)).thenReturn(Optional.of(s));
    when(ninos.findById(20L)).thenReturn(Optional.of(n));

    assertEquals(10L, acceso.exigirAccesoSalon(10L, principal("12345678")).getId());
    assertEquals(20L, acceso.exigirAccesoNino(20L, principal("12345678")).getId());
  }

  @Test
  @DisplayName("Docente solo accede a su propio salón y rechaza salones ajenos con 403")
  void docenteAisladoASuSalon() {
    Usuario doc = usuario(2L, "87654321", "DOCENTE");
    Usuario otroDoc = usuario(3L, "99998888", "DOCENTE");

    Salon propio = new Salon();
    propio.setId(10L);
    propio.setDocente(doc);

    Salon ajeno = new Salon();
    ajeno.setId(11L);
    ajeno.setDocente(otroDoc);

    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(doc));
    when(salones.findById(10L)).thenReturn(Optional.of(propio));
    when(salones.findById(11L)).thenReturn(Optional.of(ajeno));

    assertEquals(10L, acceso.exigirAccesoSalon(10L, principal("87654321")).getId());

    var ex = assertThrows(
        ResponseStatusException.class,
        () -> acceso.exigirAccesoSalon(11L, principal("87654321")));
    assertEquals(403, ex.getStatusCode().value());
  }

  @Test
  @DisplayName("Apoderado solo accede a su propio hijo y rechaza hijos ajenos con 403")
  void apoderadoAisladoASusHijos() {
    Usuario padre = usuario(5L, "11223344", "PADRE");
    Nino hijoPropio = new Nino();
    hijoPropio.setId(100L);
    hijoPropio.setApoderadoId(5L);

    Nino hijoAjeno = new Nino();
    hijoAjeno.setId(101L);
    hijoAjeno.setApoderadoId(6L);

    when(usuarios.findByDni("11223344")).thenReturn(Optional.of(padre));
    when(ninos.findById(100L)).thenReturn(Optional.of(hijoPropio));
    when(ninos.findById(101L)).thenReturn(Optional.of(hijoAjeno));

    assertEquals(100L, acceso.exigirHijoPropio(100L, principal("11223344")).getId());

    var ex = assertThrows(
        ResponseStatusException.class,
        () -> acceso.exigirHijoPropio(101L, principal("11223344")));
    assertEquals(403, ex.getStatusCode().value());
  }
}
