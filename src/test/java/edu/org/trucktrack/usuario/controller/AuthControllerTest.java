package edu.org.trucktrack.usuario.controller;

import edu.org.trucktrack.usuario.exception.UsuarioExceptionHandler;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.usuario.repository.UsuarioDuplicadoException;
import edu.org.trucktrack.usuario.service.AuthService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

    private AuthService authService;
    private MockMvc mockMvc;

    @BeforeEach
    void configurar() {
        authService = mock(AuthService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new AuthController(authService, new JwtService("a".repeat(32))))
                .setControllerAdvice(new UsuarioExceptionHandler())
                .build();
    }

    @Test
    void loginValidoDevuelveOk() throws Exception {
        Usuario usuario = new Usuario(
                "ana",
                "secreta",
                "Ana Guamán",
                "VENDEDOR",
                "ana@example.com"
        );
        when(authService.autenticar("ana", "secreta"))
                .thenReturn(Optional.of(usuario));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "ana",
                                  "password": "secreta"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.username").value("ana"))
                .andExpect(jsonPath("$.rol").value("VENDEDOR"));
    }

    @Test
    void loginSinCamposDevuelveBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "",
                                  "password": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.username").isString())
                .andExpect(jsonPath("$.campos.password").isString())
                .andExpect(jsonPath("$.error")
                        .value("Los datos enviados no son válidos"));
    }

    @Test
    void registroDuplicadoDevuelveConflict() throws Exception {
        when(authService.registrar(any()))
                .thenThrow(new UsuarioDuplicadoException(
                        "El nombre de usuario o correo ya está registrado",
                        null
                ));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "ana",
                                  "password": "ClaveSegura123",
                                  "nombreCompleto": "Ana Guamán",
                                  "correo": "ana@example.com",
                                  "cedula": "0931811087"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error")
                        .value("El nombre de usuario o correo ya está registrado"));
    }

    @Test
    void cerrarSesionInvalidaLaSesionActiva() throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(AuthController.USUARIO_SESION, new Object());

        mockMvc.perform(post("/api/v1/auth/logout").session(sesion))
                .andExpect(status().isNoContent());

        assertTrue(sesion.isInvalid());
    }

    @Test
    void cerrarSesionSinSesionActivaDevuelveNoContent() throws Exception {
        mockMvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isNoContent());
    }
}
