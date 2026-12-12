package edu.org.trucktrack.integracion;

import static edu.org.trucktrack.integracion.ConductoresSoapConfig.RUTA;
import static edu.org.trucktrack.integracion.XmlConductores.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;
import org.w3c.dom.Element;

@Component
class ConductoresSoapClient {
    record Pagina(List<ConductorExterno> conductores, long total) {}
    record Intercambio(Element respuesta, long httpMs, long solicitudBytes, long respuestaBytes, String error,
                       boolean timeout) {}

    private final ApplicationContext contexto;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    ConductoresSoapClient(ApplicationContext contexto, @Value("${trucktrack.soap.token:}") String token) {
        this.contexto = contexto;
        this.token = token;
    }

    // Usa el puerto del servidor local y envía un sobre SOAP 1.1 por HTTP.
    Intercambio enviar(String operacion, Element payload) {
        Element envelope = raiz(SOAP, "s:Envelope");
        Element body = envelope.getOwnerDocument().createElementNS(SOAP, "s:Body");
        envelope.appendChild(body);
        body.appendChild(envelope.getOwnerDocument().importNode(payload, true));
        byte[] xml = bytes(envelope);
        if (!(contexto instanceof ServletWebServerApplicationContext servidor)) {
            throw new IllegalStateException("El servidor SOAP requiere un contenedor HTTP activo");
        }
        int puerto = servidor.getWebServer().getPort();
        String ruta = servidor.getServletContext().getContextPath() + RUTA;
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + ruta))
                .timeout(Duration.ofSeconds(ImportacionCsvService.SEGUNDOS + 20))
                .header("Content-Type", "text/xml; charset=UTF-8")
                .header("SOAPAction", "\"\"")
                .POST(HttpRequest.BodyPublishers.ofByteArray(xml));
        if (!token.isBlank()) builder.header("Authorization", "Bearer " + token);
        var request = builder.build();
        long inicio = System.nanoTime();
        long respuestaBytes = 0;
        long httpMs = 0;
        try {
            var response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            httpMs = elapsed(inicio);
            respuestaBytes = response.body().length;
            Element sobre = parsear(response.body());
            Element cuerpo = hijo(sobre, SOAP, "Body");
            if (cuerpo == null) throw new IllegalStateException("Respuesta SOAP sin cuerpo");
            Element fault = hijo(cuerpo, SOAP, "Fault");
            if (fault != null) {
                String mensaje = fault.getElementsByTagName("faultstring").item(0).getTextContent();
                return new Intercambio(null, httpMs, xml.length, respuestaBytes, mensaje, false);
            }
            Element salida = hijo(cuerpo, NS, operacion + "Response");
            if (salida == null || response.statusCode() >= 400) throw new IllegalStateException("Respuesta SOAP inesperada");
            return new Intercambio(salida, httpMs, xml.length, respuestaBytes, null, false);
        } catch (java.net.http.HttpTimeoutException ex) {
            return new Intercambio(null, elapsed(inicio), xml.length, respuestaBytes, "Timeout HTTP SOAP", true);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Intercambio(null, elapsed(inicio), xml.length, respuestaBytes, "Intercambio interrumpido", false);
        } catch (IOException | RuntimeException ex) {
            return new Intercambio(null, httpMs == 0 ? elapsed(inicio) : httpMs, xml.length, respuestaBytes,
                    "No se pudo leer la respuesta del servicio SOAP", false);
        }
    }

    ConductorExterno registrar(ConductorExterno conductor) {
        Element solicitud = raiz(NS, "registrarConductorRequest");
        escribir(solicitud, conductor);
        Element salida = exigir(enviar("registrarConductor", solicitud));
        return leer(hijo(salida, NS, "conductor"));
    }

    Pagina listar(Map<String, String> filtros, int pagina, int limite) {
        Element solicitud = raiz(NS, "listarConductoresRequest");
        for (String campo : List.of("nombre", "apellido", "cedula", "placa")) {
            agregar(solicitud, campo, filtros.getOrDefault(campo, ""));
        }
        agregar(solicitud, "pagina", pagina);
        agregar(solicitud, "limite", limite);
        Element salida = exigir(enviar("listarConductores", solicitud));
        var nodos = salida.getElementsByTagNameNS(NS, "conductor");
        List<ConductorExterno> conductores = new ArrayList<>(nodos.getLength());
        for (int i = 0; i < nodos.getLength(); i++) conductores.add(leer((Element) nodos.item(i)));
        return new Pagina(conductores, Long.parseLong(texto(salida, "total")));
    }

    private static Element exigir(Intercambio intercambio) {
        if (intercambio.error() != null) throw new IllegalArgumentException(intercambio.error());
        return intercambio.respuesta();
    }

    static long elapsed(long inicio) { return Duration.ofNanos(System.nanoTime() - inicio).toMillis(); }
}
