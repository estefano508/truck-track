package edu.org.trucktrack.usuario.controller;

import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.usuario.repository.UsuarioRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtFiltroTest {
    private final JwtService jwt = new JwtService("x".repeat(32));
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);

    // Se controla la emisión para probar la caducidad sin esperar media hora.
    @Test
    void rechazaCredencialesInvalidas() throws Exception {
        assertEquals(401, estado(null));
        assertEquals(401, estado(jwt.emitir("ana") + "x"));
        assertEquals(401, estado(jwt.emitir("ana", Instant.now().minusSeconds(1801))));
        verifyNoInteractions(usuarios);
    }

    @Test
    void respetaCambioDeRolConElMismoToken() throws Exception {
        String token = jwt.emitir("ana");
        when(usuarios.findByUsername("ana"))
                .thenReturn(Optional.of(new Usuario("ana", "", "Ana", "ADMIN", null)))
                .thenReturn(Optional.of(new Usuario("ana", "", "Ana", "CONDUCTOR", null)));
        assertEquals(200, estado(token));
        assertEquals(403, estado(token));
    }

    private int estado(String token) throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/conductores");
        request.setServletPath("/api/conductores");
        if (token != null) request.addHeader("Authorization", "Bearer " + token);
        var response = new MockHttpServletResponse();
        new JwtFiltro(jwt, usuarios).doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }
}
