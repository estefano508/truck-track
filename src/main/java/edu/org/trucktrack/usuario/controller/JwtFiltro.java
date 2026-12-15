package edu.org.trucktrack.usuario.controller;

import edu.org.trucktrack.usuario.repository.UsuarioRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtFiltro extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UsuarioRepository usuarios;

    public JwtFiltro(JwtService jwt, UsuarioRepository usuarios) {
        this.jwt = jwt;
        this.usuarios = usuarios;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        // Tomcat resuelve la ruta antes del filtro, incluidos los servlets con /*.
        String ruta = req.getServletPath() + (req.getPathInfo() == null ? "" : req.getPathInfo());
        if (!ruta.startsWith("/api/") || ("POST".equals(req.getMethod()) &&
                Set.of("/api/v1/auth/login", "/api/v1/auth/register").contains(ruta))) {
            chain.doFilter(req, res);
            return;
        }
        String auth = req.getHeader("Authorization");
        String nombre = auth != null && auth.startsWith("Bearer ") ? jwt.validar(auth.substring(7)) : null;
        // Consultar el rol actual hace efectivos los cambios de permiso sin esperar a que venza el JWT.
        var usuario = nombre == null ? null : usuarios.findByUsername(nombre).orElse(null);
        res.setContentType("application/json;charset=UTF-8");
        if (usuario == null) {
            res.setStatus(401);
            res.setHeader("WWW-Authenticate", "Bearer");
            res.getWriter().write("{\"error\":\"Token ausente, vencido o incorrecto\"}");
            return;
        }
        boolean admin = "ADMIN".equals(usuario.getRol());
        if (!admin && (!"CONDUCTOR".equals(usuario.getRol()) || ruta.startsWith("/api/conductores")
                || ruta.startsWith("/api/v1/integracion-conductores"))) {
            res.setStatus(403);
            res.getWriter().write("{\"error\":\"Acceso denegado\"}");
            return;
        }
        req.setAttribute(AuthController.USUARIO_SESION, usuario);
        chain.doFilter(req, res);
    }
}
