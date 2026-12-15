package edu.org.trucktrack.integracion.soap.endpoint;

import edu.org.trucktrack.integracion.dto.Carga;
import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.service.CargaService;

import java.security.MessageDigest;
import java.util.ArrayList;

import javax.xml.transform.dom.DOMSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ws.server.endpoint.annotation.*;
import org.springframework.xml.validation.XmlValidator;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.w3c.dom.Element;

import static edu.org.trucktrack.integracion.soap.xml.XmlConductores.*;
import static java.nio.charset.StandardCharsets.UTF_8;

@Endpoint
public class CargasSoapEndpoint {
    private final CargaService servicio;
    private final String secreto;
    private final XmlValidator contrato;

    public CargasSoapEndpoint(CargaService servicio,
            @Value("${trucktrack.soap.token:}") String secreto,
            @Qualifier("conductoresSchema") SimpleXsdSchema esquema) throws java.io.IOException {
        this.servicio = servicio;
        this.secreto = secreto;
        this.contrato = esquema.createValidator();
    }

    // El XSD controla la estructura. El servicio rechaza cada dato inválido por separado.
    private long verificar(Element solicitud) {
        ConductoresSoapEndpoint.verificarRuta();
        if (secreto.isBlank() || !MessageDigest.isEqual(secreto.getBytes(UTF_8),
                texto(solicitud,"credencial").getBytes(UTF_8)))
            throw new IllegalArgumentException("Credencial SOAP inválida");
        try {
            if (contrato.validate(new DOMSource(solicitud)).length > 0)
                throw new IllegalArgumentException("Solicitud fuera del contrato SOAP");
            return Long.parseLong(texto(solicitud, "cargaId").strip());
        } catch (java.io.IOException | NumberFormatException ex) {
            throw new IllegalArgumentException("Solicitud de carga inválida");
        }
    }

    @PayloadRoot(namespace=NS, localPart="enviarLoteRequest")
    @ResponsePayload
    public Element enviar(@RequestPayload Element solicitud) {
        long id = verificar(solicitud);
        var filas = new ArrayList<ConductorExterno>();
        var nodos = solicitud.getElementsByTagNameNS(NS, "conductor");
        for (int j=0; j<nodos.getLength(); j++) filas.add(leer((Element)nodos.item(j)));
        var resultado = servicio.enviar(new Carga.Lote(id, texto(solicitud,"archivo"),
                Integer.parseInt(texto(solicitud,"total").strip()),
                Integer.parseInt(texto(solicitud,"primeraLinea").strip()), filas));
        Element respuesta = resumen("enviarLoteResponse", resultado.carga());
        for (var error : resultado.errores()) {
            var detalle = agregar(respuesta, "error", null);
            agregar(detalle, "linea", error.linea());
            agregar(detalle, "tipo", error.tipo());
            agregar(detalle, "mensaje", error.mensaje());
        }
        return respuesta;
    }

    @PayloadRoot(namespace=NS, localPart="consultarCargaRequest")
    @ResponsePayload
    public Element consultar(@RequestPayload Element solicitud) {
        return resumen("consultarCargaResponse", servicio.consultar(verificar(solicitud)));
    }

    private Element resumen(String nombre, Carga carga) {
        var salida = raiz(NS, nombre);
        agregar(salida, "cargaId", carga.id());
        agregar(salida, "estado", carga.estado());
        agregar(salida, "total", carga.total());
        agregar(salida, "insertadas", carga.insertadas());
        agregar(salida, "duplicadas", carga.duplicadas());
        agregar(salida, "rechazadas", carga.rechazadas());
        return salida;
    }
}
