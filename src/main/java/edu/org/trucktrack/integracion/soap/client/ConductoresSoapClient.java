package edu.org.trucktrack.integracion.soap.client;

import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.service.ClienteEnsayos;
import edu.org.trucktrack.integracion.service.ImportacionCsvService;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;

import static edu.org.trucktrack.integracion.config.ConductoresSoapConfig.RUTA;
import static edu.org.trucktrack.integracion.soap.xml.XmlConductores.*;

@Component
public class ConductoresSoapClient implements ClienteEnsayos {
    public record Pagina(List<ConductorExterno> conductores, long total) {}
    public record Intercambio(Element respuesta, long httpMs, long solicitudBytes, long respuestaBytes, String error,
                       boolean timeout) {}

    private final ApplicationContext contexto;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public ConductoresSoapClient(ApplicationContext contexto, @Value("${trucktrack.soap.token:}") String token) {
        this.contexto = contexto;
        this.token = token;
    }

    // Usa el puerto del servidor local y envía un sobre SOAP 1.1 por HTTP.
    public Intercambio enviar(String operacion, Element payload) {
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

    // Mantiene el ensayo histórico de archivo completo separado del envío externo por lotes.
    @Override
    public Medicion importar(UUID id, byte[] bytes, ImportacionCsvService.Opciones opciones) {
        Element solicitud = raiz(NS, "importarConductoresCSVRequest");
        agregar(solicitud, "csv", Base64.getEncoder().encodeToString(bytes));
        agregar(solicitud, "prueba", opciones.prueba());
        agregar(solicitud, "sinGuardar", opciones.sinGuardar());
        agregar(solicitud, "lotes", opciones.lotes());
        agregar(solicitud, "ejecucion", id);
        var envio = enviar("importarConductoresCSV", solicitud);
        Map<String, Long> resultado = new LinkedHashMap<>();
        if (envio.respuesta() != null) {
            for (String campo : List.of("recibidos", "registrados", "duplicados", "rechazados", "lecturaMs",
                    "insercionMs", "totalServidorMs", "heapMaxBytes", "cpuHiloMs")) {
                resultado.put(campo, Long.valueOf(texto(envio.respuesta(), campo)));
            }
        }
        return new Medicion(resultado, envio.httpMs(), envio.solicitudBytes(), envio.respuestaBytes(),
                envio.error(), envio.timeout());
    }

    public ConductorExterno registrar(ConductorExterno conductor) {
        Element solicitud = raiz(NS, "registrarConductorRequest");
        escribir(solicitud, conductor);
        Element salida = exigir(enviar("registrarConductor", solicitud));
        return leer(hijo(salida, NS, "conductor"));
    }

    public Pagina listar(Map<String, String> filtros, int pagina, int limite) {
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

    public static long elapsed(long inicio) { return Duration.ofNanos(System.nanoTime() - inicio).toMillis(); }
}
