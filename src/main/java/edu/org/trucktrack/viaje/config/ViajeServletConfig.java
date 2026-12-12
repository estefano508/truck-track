package edu.org.trucktrack.viaje.config;

import edu.org.trucktrack.viaje.controller.ViajeServlet;
import edu.org.trucktrack.viaje.service.ViajeService;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class ViajeServletConfig {
    @Bean
    public ServletRegistrationBean<ViajeServlet> viajeServlet(
            ViajeService service, JsonMapper jsonMapper) {
        var registro = new ServletRegistrationBean<>(
                new ViajeServlet(service, jsonMapper), "/api/v1/viajes/*");
        registro.setName("viajeServlet");
        return registro;
    }
}
