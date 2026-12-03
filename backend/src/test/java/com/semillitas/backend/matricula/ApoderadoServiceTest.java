package com.semillitas.backend.matricula;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.semillitas.backend.auditoria.AuditoriaService;
import com.semillitas.backend.usuario.Rol;
import com.semillitas.backend.usuario.RolRepository;
import com.semillitas.backend.usuario.Usuario;
import com.semillitas.backend.usuario.UsuarioRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ApoderadoServiceTest {

  @Mock UsuarioRepository usuarios;
  @Mock RolRepository roles;
  @Mock NinoRepository ninos;
  @Mock MatriculaRepository matriculas;
  @Mock AuditoriaService auditoria;

  PasswordEncoder encoder;
  ApoderadoService apoderadoService;
  MatriculaService matriculaService;

  @BeforeEach
  void setUp() {
    encoder = new BCryptPasswordEncoder(4);
    apoderadoService = new ApoderadoService(usuarios, roles, encoder, auditoria);
    matriculaService = new MatriculaService(ninos, matriculas, usuarios, auditoria);
  }

  private Rol rol(String nombre) {
    Rol r = new Rol();
    r.setId(3);
    r.setNombre(nombre);
    return r;
  }

  private RegistrarApoderadoRequest requestValido(String password) {
    return new RegistrarApoderadoRequest(
        "44556677",
        "Lucía",
        "Fernández Quispe",
        "987654321",
        "lucia.fernandez@email.com",
        "Av. Los Jardines 450, Lima",
        password);
  }

  @Test
  @DisplayName("Registro exitoso de apoderado cifra contraseña con BCrypt y registra auditoría")
  void registrarApoderadoExitoso() {
    when(usuarios.existsByDni("44556677")).thenReturn(false);
    when(roles.findByNombre("PADRE")).thenReturn(Optional.of(rol("PADRE")));
    AtomicReference<Usuario> guardadoRef = new AtomicReference<>();
    when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      u.setId(12L);
      guardadoRef.set(u);
      return u;
    });

    ApoderadoResponse res = apoderadoService.registrar(requestValido("claveSegura99"), "12345678");

    assertEquals(12L, res.id());
    assertEquals("44556677", res.dni());
    assertEquals("Lucía", res.nombres());
    assertEquals("Fernández Quispe", res.apellidos());
    assertEquals("987654321", res.telefono());
    assertEquals("lucia.fernandez@email.com", res.email());
    assertEquals("Av. Los Jardines 450, Lima", res.direccion());
    assertTrue(res.activo());

    Usuario entidad = guardadoRef.get();
    assertNotNull(entidad);
    assertEquals("PADRE", entidad.getRol().getNombre());
    assertNotEquals("claveSegura99", entidad.getPasswordHash());
    assertTrue(encoder.matches("claveSegura99", entidad.getPasswordHash()));

    verify(auditoria).registrar("12345678", "usuario", 12L, "INSERT", null, "rol=PADRE;dni=44556677");
  }

  @Test
  @DisplayName("Registro sin contraseña genera clave interna segura cifrada con BCrypt")
  void registrarApoderadoSinPasswordGeneraHashSeguro() {
    when(usuarios.existsByDni("44556677")).thenReturn(false);
    when(roles.findByNombre("PADRE")).thenReturn(Optional.of(rol("PADRE")));
    AtomicReference<Usuario> guardadoRef = new AtomicReference<>();
    when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      u.setId(15L);
      guardadoRef.set(u);
      return u;
    });

    apoderadoService.registrar(requestValido(null), "12345678");

    Usuario entidad = guardadoRef.get();
    assertNotNull(entidad.getPasswordHash());
    assertTrue(entidad.getPasswordHash().startsWith("$2"));
  }

  @Test
  @DisplayName("DNI duplicado al registrar apoderado responde 409 y no persiste")
  void registrarApoderadoDniDuplicado() {
    when(usuarios.existsByDni("44556677")).thenReturn(true);

    var ex = assertThrows(
        ResponseStatusException.class,
        () -> apoderadoService.registrar(requestValido("clave123"), "12345678"));

    assertEquals(409, ex.getStatusCode().value());
    verify(usuarios, never()).save(any());
    verify(auditoria, never()).registrar(any(), any(), anyLong(), any(), any(), any());
  }

  @Test
  @DisplayName("Buscar apoderado por DNI existente retorna datos sin errores")
  void buscarApoderadoPorDniOk() {
    Usuario u = new Usuario();
    u.setId(20L);
    u.setDni("44556677");
    u.setNombres("Lucía");
    u.setApellidos("Fernández Quispe");
    u.setTelefono("987654321");
    u.setEmail("lucia@email.com");
    u.setDireccion("Jr. Primavera 120");
    u.setRol(rol("PADRE"));
    u.setActivo(true);
    when(usuarios.findByDni("44556677")).thenReturn(Optional.of(u));

    ApoderadoResponse res = apoderadoService.buscarPorDni("44556677");

    assertEquals("44556677", res.dni());
    assertEquals("Jr. Primavera 120", res.direccion());
  }

  @Test
  @DisplayName("Buscar apoderado con DNI inexistente responde 404")
  void buscarApoderadoNoExiste() {
    when(usuarios.findByDni("99887766")).thenReturn(Optional.empty());

    var ex = assertThrows(ResponseStatusException.class, () -> apoderadoService.buscarPorDni("99887766"));
    assertEquals(404, ex.getStatusCode().value());
  }

  @Test
  @DisplayName("Buscar DNI perteneciente a otro rol responde 409")
  void buscarApoderadoOtroRol() {
    Usuario docente = new Usuario();
    docente.setDni("87654321");
    docente.setRol(rol("DOCENTE"));
    when(usuarios.findByDni("87654321")).thenReturn(Optional.of(docente));

    var ex = assertThrows(ResponseStatusException.class, () -> apoderadoService.buscarPorDni("87654321"));
    assertEquals(409, ex.getStatusCode().value());
  }

  @Test
  @DisplayName("Apoderado recién registrado queda disponible inmediatamente para matricular un niño")
  void asociacionInmediataConMatricula() {
    AtomicReference<Usuario> guardadoRef = new AtomicReference<>();
    when(usuarios.existsByDni("44556677")).thenReturn(false);
    when(roles.findByNombre("PADRE")).thenReturn(Optional.of(rol("PADRE")));
    when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
      Usuario u = inv.getArgument(0);
      u.setId(33L);
      guardadoRef.set(u);
      return u;
    });

    ApoderadoResponse apoderado = apoderadoService.registrar(requestValido("clave123"), "12345678");

    when(usuarios.findByDni("44556677")).thenReturn(Optional.of(guardadoRef.get()));
    when(ninos.findByDni("70998877")).thenReturn(Optional.empty());
    when(ninos.save(any(Nino.class))).thenAnswer(inv -> {
      Nino n = inv.getArgument(0);
      n.setId(99L);
      return n;
    });
    when(matriculas.save(any(Matricula.class))).thenAnswer(inv -> {
      Matricula m = inv.getArgument(0);
      if (m.getId() == null) m.setId(41L);
      return m;
    });

    Matricula matricula = matriculaService.preinscribir(
        new PreinscripcionRequest("70998877", "Sofía", "Fernández", LocalDate.of(2022, 3, 15), apoderado.dni()),
        "12345678");

    assertNotNull(matricula.getCodigo());
    assertEquals(99L, matricula.getNinoId());
    verify(ninos).save(argThat(n -> Long.valueOf(33L).equals(n.getApoderadoId())));
  }
}
