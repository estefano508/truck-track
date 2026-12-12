package edu.org.trucktrack.integracion;

import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class IntegracionAccesoConfig implements WebMvcConfigurer {
    // Reutiliza la sesión de Truck-Track para proteger datos y ensayos de la interfaz.
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                    throws java.io.IOException {
                var sesion = request.getSession(false);
                if (sesion != null && sesion.getAttribute(AuthController.USUARIO_SESION) instanceof Usuario usuario) {
                    if ("ADMIN".equalsIgnoreCase(usuario.getRol())) return true;
                    response.setStatus(403);
                } else {
                    response.setStatus(401);
                }
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"error\":\"Se requiere una sesión de administrador\"}");
                return false;
            }
        }).addPathPatterns("/api/v1/integracion-conductores", "/api/v1/integracion-conductores/**");
    }
}
