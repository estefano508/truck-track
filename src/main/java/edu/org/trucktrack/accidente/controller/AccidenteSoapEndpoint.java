package edu.org.trucktrack.accidente.controller;

import edu.org.trucktrack.accidente.dto.AccidenteDTO;
import edu.org.trucktrack.accidente.dto.RutaAnalisisDTO;
import edu.org.trucktrack.accidente.dto.ZonaRiesgoDTO;
import edu.org.trucktrack.accidente.service.AccidenteService;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.Source;
import java.util.ArrayList;
import java.util.List;

@Endpoint
public class AccidenteSoapEndpoint {
    private static final String NAMESPACE = "http://trucktrack.edu.org/accidentes";
    private final AccidenteService service;

    public AccidenteSoapEndpoint(AccidenteService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "ObtenerAccidentesRequest")
    @ResponsePayload
    public Source obtenerAccidentes(@RequestPayload Source request) {
        List<AccidenteDTO> lista = service.obtenerTodos();
        Document response = respuesta("ObtenerAccidentesResponse");
        addText(response, response.getDocumentElement(), "total", lista.size());
        addAccidentes(response, response.getDocumentElement(), lista);
        return new DOMSource(response);
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "BuscarPorZonaRequest")
    @ResponsePayload
    public Source buscarPorZona(@RequestPayload Source request) {
        Element entrada = requestElement(request);
        List<AccidenteDTO> lista = service.buscarPorZona(intField(entrada, "zona"));
        Document response = respuesta("BuscarPorZonaResponse");
        addText(response, response.getDocumentElement(), "total", lista.size());
        addAccidentes(response, response.getDocumentElement(), lista);
        return new DOMSource(response);
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "BuscarCercanosRequest")
    @ResponsePayload
    public Source buscarCercanos(@RequestPayload Source request) {
        Element entrada = requestElement(request);
        List<AccidenteDTO> lista = service.buscarCercanos(
                doubleField(entrada, "latitud"), doubleField(entrada, "longitud"),
                doubleField(entrada, "radioMetros"));
        Document response = respuesta("BuscarCercanosResponse");
        addText(response, response.getDocumentElement(), "total", lista.size());
        addAccidentes(response, response.getDocumentElement(), lista);
        return new DOMSource(response);
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "AnalizarRutaRequest")
    @ResponsePayload
    public Source analizarRuta(@RequestPayload Source request) {
        Element entrada = requestElement(request);
        double distancia = doubleField(entrada, "distanciaMetros");
        NodeList nodos = entrada.getElementsByTagNameNS(NAMESPACE, "punto");
        List<double[]> puntos = new ArrayList<>(nodos.getLength());
        for (int i = 0; i < nodos.getLength(); i++) {
            Element punto = (Element) nodos.item(i);
            puntos.add(new double[]{doubleField(punto, "longitud"), doubleField(punto, "latitud")});
        }
        RutaAnalisisDTO analisis = service.analizarRuta(puntos, distancia);
        Document response = respuesta("AnalizarRutaResponse");
        Element root = response.getDocumentElement();
        addText(response, root, "accidentesCercanos", analisis.accidentesCercanos());
        addText(response, root, "fallecidos", analisis.fallecidos());
        addText(response, root, "lesionados", analisis.lesionados());
        addAccidentes(response, root, analisis.accidentes());
        Element zonas = addElement(response, root, "zonasRiesgo");
        for (ZonaRiesgoDTO zona : analisis.zonasRiesgo()) {
            Element item = addElement(response, zonas, "zona");
            addText(response, item, "longitud", zona.longitud());
            addText(response, item, "latitud", zona.latitud());
            addText(response, item, "cantidad", zona.cantidad());
            addText(response, item, "fallecidos", zona.fallecidos());
            addText(response, item, "lesionados", zona.lesionados());
            addText(response, item, "nivel", zona.nivel());
        }
        return new DOMSource(response);
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "ObtenerEstadisticasRequest")
    @ResponsePayload
    public Source obtenerEstadisticas(@RequestPayload Source request) {
        var stats = service.obtenerEstadisticas();
        Document response = respuesta("ObtenerEstadisticasResponse");
        Element root = response.getDocumentElement();
        addText(response, root, "totalAccidentes", stats.totalAccidentes());
        addText(response, root, "fallecidos", stats.fallecidos());
        addText(response, root, "lesionados", stats.lesionados());
        addText(response, root, "naturalezaDatos", stats.naturalezaDatos());
        return new DOMSource(response);
    }

    // Transforma el payload con la resolución de recursos externos deshabilitada.
    private Element requestElement(Source source) {
        try {
            DOMResult result = new DOMResult();
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            factory.newTransformer().transform(source, result);
            Node node = result.getNode();
            return node instanceof Document document
                    ? document.getDocumentElement() : (Element) node;
        } catch (Exception e) {
            throw new IllegalArgumentException("La solicitud SOAP no contiene XML válido", e);
        }
    }

    private Document respuesta(String nombre) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            Document document = factory.newDocumentBuilder().newDocument();
            Element root = document.createElementNS(NAMESPACE, "tns:" + nombre);
            root.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:tns", NAMESPACE);
            document.appendChild(root);
            return document;
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo crear la respuesta SOAP", e);
        }
    }

    // Serializa las filas geográficas según el contrato de accidentes.
    private void addAccidentes(Document document, Element parent, List<AccidenteDTO> lista) {
        Element wrapper = addElement(document, parent, "accidentes");
        for (AccidenteDTO accidente : lista) {
            Element item = addElement(document, wrapper, "accidente");
            addText(document, item, "id", accidente.id());
            addText(document, item, "longitud", accidente.longitud());
            addText(document, item, "latitud", accidente.latitud());
            addOptional(document, item, "mes", accidente.mes());
            addOptional(document, item, "diaSemana", accidente.diaSemana());
            addOptional(document, item, "franjaHoraria", accidente.franjaHoraria());
            addOptional(document, item, "codigoCanton", accidente.codigoCanton());
            addOptional(document, item, "codigoParroquia", accidente.codigoParroquia());
            addOptional(document, item, "zona", accidente.zona());
            addOptional(document, item, "tipoSiniestro", accidente.tipoSiniestro());
            addOptional(document, item, "causaCodigo", accidente.causaCodigo());
            addText(document, item, "fallecidos", accidente.fallecidos());
            addText(document, item, "lesionados", accidente.lesionados());
        }
    }

    private void addOptional(Document document, Element parent, String name, Object value) {
        if (value != null) addText(document, parent, name, value);
    }

    private void addText(Document document, Element parent, String name, Object value) {
        Element child = addElement(document, parent, name);
        child.setTextContent(String.valueOf(value));
    }

    private Element addElement(Document document, Element parent, String name) {
        Element child = document.createElementNS(NAMESPACE, "tns:" + name);
        parent.appendChild(child);
        return child;
    }

    private int intField(Element element, String name) {
        return Integer.parseInt(field(element, name));
    }

    private double doubleField(Element element, String name) {
        double value = Double.parseDouble(field(element, name));
        if (!Double.isFinite(value)) throw new IllegalArgumentException("El valor " + name + " debe ser finito");
        return value;
    }

    private String field(Element element, String name) {
        NodeList values = element.getElementsByTagNameNS(NAMESPACE, name);
        if (values.getLength() == 0) throw new IllegalArgumentException("Falta el campo SOAP " + name);
        return values.item(0).getTextContent();
    }
}
