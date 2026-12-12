
package edu.org.trucktrack.usuario.config;

import edu.org.trucktrack.usuario.repository.UsuarioRepository;
import edu.org.trucktrack.usuario.service.AuthService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración del módulo usuario.
 * Aquí se crean y conectan los objetos necesarios
 * para la autenticación.
 */
@Configuration
public class UsuarioServletConfig {

    /**
     * Bean del servicio de autenticación.
     * Spring inyecta automáticamente el repositorio.
     */
    @Bean
    public AuthService authService(
            UsuarioRepository usuarioRepository) {

        return new AuthService(usuarioRepository);
    }
}
