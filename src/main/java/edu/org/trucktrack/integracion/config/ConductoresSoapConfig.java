package edu.org.trucktrack.integracion.config;

import edu.org.trucktrack.integracion.service.ImportacionCsvService;
import edu.org.trucktrack.integracion.soap.endpoint.CargasSoapEndpoint;
import edu.org.trucktrack.integracion.soap.endpoint.ConductoresSoapEndpoint;
import edu.org.trucktrack.integracion.soap.xml.XmlConductores;

import jakarta.servlet.http.HttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import java.util.concurrent.Semaphore;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.ws.soap.server.endpoint.AbstractSoapFaultDefinitionExceptionResolver;
import org.springframework.ws.soap.server.endpoint.SoapFaultDefinition;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;

@Configuration
public class ConductoresSoapConfig {
    public static final String RUTA = "/ws/conductores";
    public static final long MAX_SOAP_BYTES = ImportacionCsvService.MAX_BYTES / 3L * 4 + 8192;

    // Publica ambos contratos en el despachador SOAP existente.
    @Bean
    public SimpleXsdSchema conductoresSchema() {
        return new SimpleXsdSchema(new ClassPathResource("conductores.xsd"));
    }

    @Bean("conductores")
    public DefaultWsdl11Definition conductoresWsdl(SimpleXsdSchema conductoresSchema) {
        var wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("ConductoresPort");
        wsdl.setTargetNamespace(XmlConductores.NS);
        wsdl.setLocationUri(RUTA);
        wsdl.setSchema(conductoresSchema);
        return wsdl;
    }

    // Limita el mensaje antes de que SAAJ cargue el XML en memoria.
    @Bean
    public FilterRegistrationBean<jakarta.servlet.Filter> limiteSoapConductores(
            @Value("${trucktrack.soap.token:}") String token) {
        var mensajesGrandes = new Semaphore(1);
        var filtro = new FilterRegistrationBean<jakarta.servlet.Filter>((request, response, chain) -> {
            var http = (jakarta.servlet.http.HttpServletRequest) request;
            long longitud = http.getContentLengthLong();
            // Algunos clientes SOAP solicitan el contrato con el sufijo ?wsdl.
            if ("GET".equals(http.getMethod()) && http.getParameter("wsdl") != null) {
                http.getRequestDispatcher(RUTA + ".wsdl").forward(request, response);
                return;
            }
            if (!"POST".equals(http.getMethod())) {
                chain.doFilter(request, response);
                return;
            }
            var salida = (HttpServletResponse) response;
            String presentado = http.getHeader("Authorization");
            boolean autorizado = token.isBlank()
                    ? java.net.InetAddress.getByName(http.getRemoteAddr()).isLoopbackAddress()
                    : presentado != null && MessageDigest.isEqual(("Bearer " + token).getBytes(StandardCharsets.UTF_8),
                            presentado.getBytes(StandardCharsets.UTF_8));
            if (!autorizado) {
                escribirFault(salida, 401, "Acceso SOAP no autorizado");
            } else if (longitud < 0 || longitud > MAX_SOAP_BYTES) {
                escribirFault(salida, longitud < 0 ? 411 : 413, "Content-Length requerido y limitado");
            } else if (http.getContentType() == null || !"text/xml".equalsIgnoreCase(
                    http.getContentType().split(";", 2)[0].strip())) {
                escribirFault(salida, 415, "Se requiere SOAP 1.1 con Content-Type text/xml");
            } else {
                boolean grande = longitud > 4 * 1024 * 1024;
                if (grande && !mensajesGrandes.tryAcquire()) {
                    escribirFault(salida, 429, "Ya se está recibiendo un mensaje SOAP de gran tamaño");
                    return;
                }
                try {
                    request.setAttribute(RUTA, Boolean.TRUE);
                    chain.doFilter(request, response);
                } finally {
                    if (grande) mensajesGrandes.release();
                }
            }
        });
        filtro.addUrlPatterns(RUTA);
        return filtro;
    }

    private static void escribirFault(HttpServletResponse salida, int estado, String mensaje)
            throws java.io.IOException {
        salida.setStatus(estado);
        salida.setContentType("text/xml;charset=UTF-8");
        salida.getWriter().write("""
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body><s:Fault>
                <faultcode>s:Client</faultcode><faultstring>%s</faultstring>
                </s:Fault></s:Body></s:Envelope>
                """.formatted(mensaje));
    }

    // Emite fallos de cliente para entradas inválidas y oculta detalles internos al consumidor.
    @Bean
    public AbstractSoapFaultDefinitionExceptionResolver conductoresFaults(ConductoresSoapEndpoint endpoint, CargasSoapEndpoint cargas) {
        var resolver = new AbstractSoapFaultDefinitionExceptionResolver() {
            @Override
            protected SoapFaultDefinition getFaultDefinition(Object target, Exception error) {
                var fault = new SoapFaultDefinition();
                if (error instanceof IllegalArgumentException) {
                    fault.setFaultCode(SoapFaultDefinition.CLIENT);
                    fault.setFaultStringOrReason(error.getMessage());
                } else {
                    fault.setFaultCode(SoapFaultDefinition.SERVER);
                    fault.setFaultStringOrReason(error instanceof TransactionTimedOutException
                            || error instanceof QueryTimeoutException ? ImportacionCsvService.TIEMPO_AGOTADO
                            : "No se pudo procesar la operación");
                }
                return fault;
            }
        };
        resolver.setMappedEndpoints(Set.of(endpoint, cargas));
        resolver.setOrder(0);
        return resolver;
    }
}
