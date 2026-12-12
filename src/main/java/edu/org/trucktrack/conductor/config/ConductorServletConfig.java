
package edu.org.trucktrack.conductor.config;

import edu.org.trucktrack.conductor.controller.ConductorServlet;
import edu.org.trucktrack.conductor.service.ConductorService;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import tools.jackson.databind.json.JsonMapper;

/**
 * Registra el Servlet en el servidor web (Tomcat)
 * que incluye Spring Boot.
 *
 * Permite atender las peticiones HTTP del módulo
 * de conductores.
 */
@Configuration
public class ConductorServletConfig {

    @Bean
    public ServletRegistrationBean<ConductorServlet> conductorServlet(
            ConductorService conductorService,
            JsonMapper jsonMapper) {

        ConductorServlet servlet =
                new ConductorServlet(conductorService, jsonMapper);

        // Atiende /api/conductores y /api/conductores/5, /api/conductores/6, etc.
        ServletRegistrationBean<ConductorServlet> registro =
                new ServletRegistrationBean<>(
                        servlet,
                        "/api/conductores/*"
                );

        registro.setName("conductorServlet");

        return registro;
    }
}
