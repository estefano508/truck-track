package edu.org.trucktrack.integracion.soap.endpoint;

import edu.org.trucktrack.integracion.config.ConductoresSoapConfig;
import edu.org.trucktrack.integracion.service.ConductorExternoService;
import edu.org.trucktrack.integracion.service.ImportacionCsvService;

import java.util.Base64;
import java.util.UUID;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.springframework.ws.transport.context.TransportContextHolder;
import org.springframework.ws.transport.http.HttpServletConnection;
import org.w3c.dom.Element;

import static edu.org.trucktrack.integracion.soap.xml.XmlConductores.*;

@Endpoint
public class ConductoresSoapEndpoint {
    private final ConductorExternoService conductores;
    private final ImportacionCsvService importar;

    public ConductoresSoapEndpoint(ConductorExternoService conductores, ImportacionCsvService importar) {
        this.conductores = conductores;
        this.importar = importar;
    }

    // Traduce el contrato SOAP a operaciones del directorio externo.
    @PayloadRoot(namespace = NS, localPart = "registrarConductorRequest")
    @ResponsePayload
    public Element registrar(@RequestPayload Element request) {
        verificarRuta();
        Element respuesta = raiz(NS, "registrarConductorResponse");
        escribir(respuesta, conductores.registrar(leer(hijo(request, NS, "conductor"))));
        return respuesta;
    }

    @PayloadRoot(namespace = NS, localPart = "listarConductoresRequest")
    @ResponsePayload
    public Element listar(@RequestPayload Element request) {
        verificarRuta();
        var pagina = conductores.listar(filtros(request), entero(request, "pagina", 0), entero(request, "limite", 50));
        Element respuesta = raiz(NS, "listarConductoresResponse");
        agregar(respuesta, "total", pagina.total());
        pagina.conductores().forEach(c -> escribir(respuesta, c));
        return respuesta;
    }

    @PayloadRoot(namespace = NS, localPart = "contarConductoresRequest")
    @ResponsePayload
    public Element contar(@RequestPayload Element request) {
        verificarRuta();
        Element respuesta = raiz(NS, "contarConductoresResponse");
        agregar(respuesta, "total", conductores.contar(filtros(request)));
        return respuesta;
    }

    @PayloadRoot(namespace = NS, localPart = "buscarConductorPorCedulaRequest")
    @ResponsePayload
    public Element buscarCedula(@RequestPayload Element request) {
        return buscar(request, "cedula", "buscarConductorPorCedulaResponse");
    }

    @PayloadRoot(namespace = NS, localPart = "buscarConductorPorPlacaRequest")
    @ResponsePayload
    public Element buscarPlaca(@RequestPayload Element request) {
        return buscar(request, "placa", "buscarConductorPorPlacaResponse");
    }

    // Decodifica Base64 antes de entregar el CSV UTF-8 al servicio transaccional.
    @PayloadRoot(namespace = NS, localPart = "importarConductoresCSVRequest")
    @ResponsePayload
    public Element importar(@RequestPayload Element request) {
        verificarRuta();
        String base64 = texto(request, "csv");
        if (base64.length() > ImportacionCsvService.MAX_BYTES / 3 * 4 + 4096) {
            throw new IllegalArgumentException("Tamaño Base64 fuera del límite");
        }
        byte[] bytes = Base64.getDecoder().decode(base64.replaceAll("[ \\t\\r\\n]", ""));
        String ejecucion = texto(request, "ejecucion").strip();
        var m = importar.importar(bytes, ejecucion.isEmpty() ? null : UUID.fromString(ejecucion),
                new ImportacionCsvService.Opciones(booleano(request, "prueba"),
                        booleano(request, "sinGuardar"), booleano(request, "lotes")));
        Element respuesta = raiz(NS, "importarConductoresCSVResponse");
        agregar(respuesta, "recibidos", m.recibidos());
        agregar(respuesta, "registrados", m.registrados());
        agregar(respuesta, "duplicados", m.duplicados());
        agregar(respuesta, "rechazados", m.rechazados());
        agregar(respuesta, "csvBytes", m.csvBytes());
        agregar(respuesta, "lecturaMs", m.lecturaMs());
        agregar(respuesta, "insercionMs", m.insercionMs());
        agregar(respuesta, "totalServidorMs", m.totalServidorMs());
        agregar(respuesta, "heapMaxBytes", m.heapMaxBytes());
        agregar(respuesta, "cpuHiloMs", m.cpuHiloMs());
        agregar(respuesta, "sinGuardar", m.sinGuardar());
        return respuesta;
    }

    private Element buscar(Element request, String campo, String nombreRespuesta) {
        verificarRuta();
        String valor = texto(request, campo).strip();
        if (valor.isEmpty()) throw new IllegalArgumentException("Falta el campo " + campo);
        Element respuesta = raiz(NS, nombreRespuesta);
        conductores.buscar(campo.equals("cedula") ? valor : "", campo.equals("placa") ? valor : "")
                .forEach(c -> escribir(respuesta, c));
        return respuesta;
    }

    // El despachador es compartido con Accidentes; exige el filtro del módulo.
    static void verificarRuta() {
        var contexto = TransportContextHolder.getTransportContext();
        if (contexto != null && contexto.getConnection() instanceof HttpServletConnection http
                && Boolean.TRUE.equals(http.getHttpServletRequest().getAttribute(ConductoresSoapConfig.RUTA))) return;
        throw new IllegalArgumentException("Use la dirección SOAP publicada en el WSDL");
    }

    private static ConductorExternoService.Filtros filtros(Element request) {
        return new ConductorExternoService.Filtros(texto(request, "nombre").strip(),
                texto(request, "apellido").strip(), texto(request, "cedula").strip(), texto(request, "placa").strip());
    }

    private static int entero(Element request, String campo, int defecto) {
        String valor = texto(request, campo).strip();
        return valor.isEmpty() ? defecto : Integer.parseInt(valor);
    }

    private static boolean booleano(Element request, String campo) {
        return switch (texto(request, campo).strip()) {
            case "true", "1" -> true;
            case "", "false", "0" -> false;
            default -> throw new IllegalArgumentException("Valor booleano inválido: " + campo);
        };
    }
}
