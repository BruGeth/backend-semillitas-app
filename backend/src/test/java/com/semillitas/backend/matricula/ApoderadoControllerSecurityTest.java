package com.semillitas.backend.matricula;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.semillitas.backend.config.SecurityConfig;
import com.semillitas.backend.security.JwtFilter;
import com.semillitas.backend.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(MatriculaController.class)
@Import({SecurityConfig.class, JwtFilter.class, JwtService.class})
@TestPropertySource(properties = {
    "app.jwt.secret=semillitas_test_jwt_secret_key_32chars_min!",
    "app.jwt.expiration-ms=3600000",
    "app.cors.allowed-origins=http://localhost:5173"
})
class ApoderadoControllerSecurityTest {

  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;

  @MockitoBean MatriculaService matriculaService;
  @MockitoBean ApoderadoService apoderadoService;

  private String validPayloadJson() {
    return """
        {
          "dni": "44556677",
          "nombres": "Lucía",
          "apellidos": "Fernández",
          "telefono": "987654321",
          "email": "lucia@email.com",
          "direccion": "Av. Los Jardines 450",
          "password": "claveSegura99"
        }
        """;
  }

  @Test
  @DisplayName("Sin token JWT rechaza con 401")
  void sinTokenResponde401() throws Exception {
    mvc.perform(post("/api/matriculas/apoderados")
            .contentType(MediaType.APPLICATION_JSON)
            .content(validPayloadJson()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("Rol DOCENTE no puede registrar ni buscar apoderados (403)")
  void docenteNoAutorizadoResponde403() throws Exception {
    String token = jwt.generar("87654321", "DOCENTE");

    mvc.perform(post("/api/matriculas/apoderados")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(validPayloadJson()))
        .andExpect(status().isForbidden());

    mvc.perform(get("/api/matriculas/apoderados/44556677")
            .header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Rol PADRE no puede registrar apoderados (403)")
  void padreNoAutorizadoResponde403() throws Exception {
    String token = jwt.generar("11223344", "PADRE");

    mvc.perform(post("/api/matriculas/apoderados")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(validPayloadJson()))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Rol DIRECTORA registra apoderado válido y responde 201 sin exponer contraseña")
  void directoraRegistraApoderado201() throws Exception {
    String token = jwt.generar("12345678", "DIRECTORA");
    when(apoderadoService.registrar(any(RegistrarApoderadoRequest.class), eq("12345678")))
        .thenReturn(new ApoderadoResponse(
            10L, "44556677", "Lucía", "Fernández", "987654321", "lucia@email.com", "Av. Los Jardines 450", true));

    mvc.perform(post("/api/matriculas/apoderados")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(validPayloadJson()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id").value(10))
        .andExpect(jsonPath("$.dni").value("44556677"))
        .andExpect(jsonPath("$.direccion").value("Av. Los Jardines 450"))
        .andExpect(jsonPath("$.password").doesNotExist())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
  }

  @Test
  @DisplayName("Datos inválidos o campos obligatorios vacíos responden 400 con errores por campo")
  void payloadInvalidoResponde400() throws Exception {
    String token = jwt.generar("12345678", "DIRECTORA");
    String invalido = """
        {
          "dni": "123",
          "nombres": "",
          "apellidos": " ",
          "telefono": "abc",
          "email": "no-es-correo",
          "direccion": ""
        }
        """;

    mvc.perform(post("/api/matriculas/apoderados")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(invalido))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.dni").exists())
        .andExpect(jsonPath("$.nombres").exists())
        .andExpect(jsonPath("$.apellidos").exists())
        .andExpect(jsonPath("$.telefono").exists())
        .andExpect(jsonPath("$.email").exists())
        .andExpect(jsonPath("$.direccion").exists());
  }

  @Test
  @DisplayName("DNI duplicado responde 409 Conflict")
  void dniDuplicadoResponde409() throws Exception {
    String token = jwt.generar("12345678", "DIRECTORA");
    when(apoderadoService.registrar(any(RegistrarApoderadoRequest.class), eq("12345678")))
        .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese DNI"));

    mvc.perform(post("/api/matriculas/apoderados")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(validPayloadJson()))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("Rol DIRECTORA puede consultar apoderado por DNI")
  void directoraConsultaPorDni200() throws Exception {
    String token = jwt.generar("12345678", "DIRECTORA");
    when(apoderadoService.buscarPorDni("44556677"))
        .thenReturn(new ApoderadoResponse(
            10L, "44556677", "Lucía", "Fernández", "987654321", "lucia@email.com", "Av. Los Jardines 450", true));

    mvc.perform(get("/api/matriculas/apoderados/44556677")
            .header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dni").value("44556677"))
        .andExpect(jsonPath("$.nombres").value("Lucía"));
  }

  @Test
  @DisplayName("Apoderado no registrado responde 404 sin convertirse en 401")
  void apoderadoNoRegistradoResponde404() throws Exception {
    String token = jwt.generar("12345678", "DIRECTORA");
    when(apoderadoService.buscarPorDni("99887766"))
        .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Apoderado no registrado"));

    mvc.perform(get("/api/matriculas/apoderados/99887766")
            .header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("Apoderado no registrado"));
  }
}
