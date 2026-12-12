package edu.org.trucktrack.integracion;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

final class XmlConductores {
    static final String NS = "https://trucktrack.edu.org/conductores";
    static final String SOAP = "http://schemas.xmlsoap.org/soap/envelope/";
    static final String[] CAMPOS = {"id", "placa", "nombre", "apellido", "cedula", "correo"};

    private XmlConductores() {}

    // Construye nodos de texto para que el XML escape los datos automáticamente.
    static Element raiz(String ns, String nombre) {
        try {
            var doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            var elemento = doc.createElementNS(ns, nombre);
            doc.appendChild(elemento);
            return elemento;
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo construir el XML", ex);
        }
    }

    static Element agregar(Element parent, String nombre, Object valor) {
        Element hijo = parent.getOwnerDocument().createElementNS(NS, nombre);
        if (valor != null) hijo.setTextContent(valor.toString());
        parent.appendChild(hijo);
        return hijo;
    }

    static void escribir(Element parent, ConductorExterno c) {
        Element hijo = agregar(parent, "conductor", null);
        Object[] valores = {c.id(), c.placa(), c.nombre(), c.apellido(), c.cedula(), c.correo()};
        for (int i = 0; i < CAMPOS.length; i++) agregar(hijo, CAMPOS[i], valores[i]);
    }

    static ConductorExterno leer(Element hijo) {
        if (hijo == null) throw new IllegalArgumentException("Falta el conductor");
        return new ConductorExterno(texto(hijo, "id"), texto(hijo, "placa"), texto(hijo, "nombre"),
                texto(hijo, "apellido"), texto(hijo, "cedula"), texto(hijo, "correo"));
    }

    static Element hijo(Element parent, String ns, String nombre) {
        for (Node nodo = parent.getFirstChild(); nodo != null; nodo = nodo.getNextSibling()) {
            if (nodo instanceof Element elemento && nombre.equals(elemento.getLocalName())
                    && ns.equals(elemento.getNamespaceURI())) return elemento;
        }
        return null;
    }

    static String texto(Element parent, String nombre) {
        Element hijo = hijo(parent, NS, nombre);
        return hijo == null ? "" : hijo.getTextContent();
    }

    static byte[] bytes(Element elemento) {
        try {
            var factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            var salida = new ByteArrayOutputStream();
            factory.newTransformer().transform(new DOMSource(elemento), new StreamResult(salida));
            return salida.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo serializar el XML", ex);
        }
    }

    // Deshabilita DTD y entidades externas al leer la respuesta HTTP del servicio.
    static Element parsear(byte[] bytes) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes)).getDocumentElement();
        } catch (Exception ex) {
            throw new IllegalStateException("Respuesta SOAP inválida", ex);
        }
    }
}
