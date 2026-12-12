package edu.org.trucktrack.accidente.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

@EnableWs
@Configuration
public class WebServiceConfig {
    // Atiende los contratos SOAP en un único despachador.
    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(
            ApplicationContext applicationContext) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(applicationContext);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "accidentes")
    public DefaultWsdl11Definition accidentesWsdl(XsdSchema accidentesSchema) {
        DefaultWsdl11Definition definition = new DefaultWsdl11Definition();
        definition.setPortTypeName("AccidentesPort");
        definition.setLocationUri("/ws");
        definition.setTargetNamespace("http://trucktrack.edu.org/accidentes");
        definition.setSchema(accidentesSchema);
        return definition;
    }

    @Bean
    public XsdSchema accidentesSchema() {
        return new SimpleXsdSchema(new ClassPathResource("accidentes.xsd"));
    }
}
