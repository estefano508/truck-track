package edu.org.trucktrack.validacion.service;

import edu.org.trucktrack.conductor.controller.ConductorServlet;
import edu.org.trucktrack.conductor.repository.ConductorRepository;
import edu.org.trucktrack.conductor.service.ConductorService;
import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.viaje.controller.ViajeServlet;
import edu.org.trucktrack.viaje.repository.ViajeRepository;
import edu.org.trucktrack.viaje.service.ViajeService;
import jakarta.servlet.Servlet;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FormulariosTest {
    private final JsonMapper json = new JsonMapper();

    // Se envía JSON sin pasar por React para verificar la validación independiente del servidor.
    private MockHttpServletResponse enviar(Servlet servlet, String rol, String cuerpo) throws Exception {
        var req = new MockHttpServletRequest("POST", "/");
        req.setAttribute(AuthController.USUARIO_SESION, new Usuario("ana", "", "Ana", rol, null));
        req.setContentType("application/json");
        req.setContent(cuerpo.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var respuesta = new MockHttpServletResponse();
        servlet.service(req, respuesta);
        return respuesta;
    }

    @Test
    void devuelveCamposYNoPersisteDatosInvalidos() throws Exception {
        var repo = mock(ConductorRepository.class);
        var servlet = new ConductorServlet(new ConductorService(repo), json);
        var respuesta = enviar(servlet,"ADMIN","{}");
        assertEquals(400, respuesta.getStatus());
        assertEquals(4, json.readTree(respuesta.getContentAsString()).path("campos").size());
        verifyNoInteractions(repo);
    }

    @Test
    void placaDuplicadaSeAsociaAlCampo() throws Exception {
        var repo = mock(ConductorRepository.class);
        when(repo.existsByPlaca("PAA-1000")).thenReturn(true);
        var servlet = new ConductorServlet(new ConductorService(repo), json);
        var respuesta = enviar(servlet,"ADMIN","""
                {"placa":"PAA-1000","conductor":"Ana","estado":"Activo","ruta":"Quito"}
                """);
        assertEquals(409, respuesta.getStatus());
        assertTrue(json.readTree(respuesta.getContentAsString()).path("campos").has("placa"));
    }

    @Test
    void distingueOdometroAusenteDeCero() throws Exception {
        var servlet = new ViajeServlet(new ViajeService(mock(ViajeRepository.class)), json);
        var respuesta = enviar(servlet,"CONDUCTOR","{}");
        assertEquals(400, respuesta.getStatus());
        assertTrue(json.readTree(respuesta.getContentAsString()).path("campos").has("kilometrajeInicio"));
    }
}
