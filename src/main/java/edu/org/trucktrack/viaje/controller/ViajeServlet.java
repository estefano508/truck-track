package edu.org.trucktrack.viaje.controller;

import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.viaje.dto.AlertaRequest;
import edu.org.trucktrack.viaje.dto.EntregaRequest;
import edu.org.trucktrack.viaje.service.ReglaViaje;
import edu.org.trucktrack.viaje.dto.CombustibleRequest;
import edu.org.trucktrack.viaje.dto.FinalizarViajeRequest;
import edu.org.trucktrack.viaje.dto.ViajeRequest;
import edu.org.trucktrack.viaje.service.ViajeService;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Map;
import edu.org.trucktrack.validacion.service.CamposInvalidos;

public class ViajeServlet extends HttpServlet {
    private final ViajeService service;
    private final JsonMapper jsonMapper;

    public ViajeServlet(ViajeService service, JsonMapper jsonMapper) {
        this.service = service;
        this.jsonMapper = jsonMapper;
    }

    // Un solo manejo de errores para todos los verbos del servlet.
    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Usuario usuario = usuarioSesion(request, response);
        if (usuario == null) return;
        String verbo = request.getMethod();
        String ruta = request.getPathInfo();
        String nombre = usuario.getUsername();
        boolean admin = esAdmin(usuario);
        try {
            if (!java.util.Set.of("GET", "POST", "PUT", "DELETE").contains(verbo)) {
                response.setHeader("Allow", "GET, POST, PUT, DELETE");
                error(response, 405, "Método no permitido");
                return;
            }
            if (!"GET".equals(verbo) && admin) throw new ReglaViaje(403, "Solo el conductor puede modificar el recorrido");
            if (("POST".equals(verbo) || "PUT".equals(verbo)) && !esJson(request))
                throw new ReglaViaje(415, "Se requiere JSON");
            if (ruta == null || ruta.equals("/")) {
                if ("GET".equals(verbo)) {
                    escribirJson(response, 200, service.listar(nombre, admin));
                } else if ("POST".equals(verbo)) {
                    var viaje = service.crear(leer(request, ViajeRequest.class, "kilometrajeInicio", "distanciaPrevistaKm", "combustiblePrevistoLitros"),
                            nombre, usuario.getNombreCompleto());
                    response.setHeader("Location", "/api/v1/viajes/" + viaje.id());
                    escribirJson(response, 201, viaje);
                } else throw new ReglaViaje(405, "Falta el identificador del viaje");
                return;
            }
            if ("/notificaciones".equals(ruta) && "GET".equals(verbo)) {
                escribirJson(response, 200, service.notificaciones(nombre, admin));
                return;
            }
            String[] partes = ruta.substring(1).split("/");
            if (partes.length < 1 || partes.length > 3 || (partes.length == 3 && !"combustible".equals(partes[1])))
                throw new ReglaViaje(404, "Recurso no encontrado");
            long id = Long.parseLong(partes[0]);
            Long carga = partes.length == 3 ? Long.valueOf(partes[2]) : null;
            String recurso = partes.length == 1 ? "viaje" : (carga == null ? partes[1] : "detalle");
            if (partes.length == 2 && !java.util.Set.of("combustible", "finalizar", "alerta").contains(recurso))
                throw new ReglaViaje(404, "Recurso no encontrado");
            switch (verbo + " " + recurso) {
                case "GET viaje" -> escribirJson(response, 200, service.obtenerPropio(id, nombre, admin));
                case "PUT viaje" -> escribirJson(response, 200, service.editar(id,
                        jsonMapper.readValue(request.getInputStream(), EntregaRequest.class), nombre));
                case "DELETE viaje" -> {
                    service.eliminar(id, nombre);
                    response.setStatus(204);
                }
                case "GET combustible" -> escribirJson(response, 200, service.cargas(id, nombre, admin));
                case "GET detalle" -> escribirJson(response, 200, service.cargas(id, nombre, admin).stream()
                        .filter(fila -> fila.id() == carga).findFirst()
                        .orElseThrow(() -> new ReglaViaje(404, "Carga no encontrada")));
                case "POST combustible", "PUT detalle" -> {
                    var fila = service.combustible(id, carga,
                            leer(request, CombustibleRequest.class, "litros", "precio"), nombre);
                    if (carga == null) response.setHeader("Location", "/api/v1/viajes/" + id + "/combustible/" + fila.id());
                    escribirJson(response, carga == null ? 201 : 200, fila);
                }
                case "DELETE detalle" -> {
                    service.eliminarCarga(id, carga, nombre);
                    response.setStatus(204);
                }
                case "POST finalizar" -> escribirJson(response, 200, service.finalizar(id,
                        leer(request, FinalizarViajeRequest.class, "kilometrajeFinal"), nombre, false));
                case "POST alerta" -> {
                    service.alerta(id, jsonMapper.readValue(request.getInputStream(), AlertaRequest.class), nombre, false);
                    response.setStatus(201);
                }
                default -> error(response, 405, "Método no permitido");
            }
        } catch (CamposInvalidos e) {
            escribirJson(response, 400, Map.of("mensaje", e.getMessage(), "campos", e.campos()));
        } catch (ReglaViaje e) {
            error(response, e.estado, e.getMessage());
        } catch (JacksonException | NumberFormatException e) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, "Los datos enviados no son válidos");
        } catch (IllegalArgumentException e) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (RuntimeException e) {
            log("Error al procesar solicitud de viajes", e);
            error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "No se pudo procesar la solicitud");
        }
    }

    // Jackson puede convertir una lectura ausente en cero al usar double primitivo.
    private <T> T leer(HttpServletRequest request, Class<T> tipo, String... numeros) throws IOException {
        var json = jsonMapper.readTree(request.getInputStream());
        var campos = new java.util.LinkedHashMap<String,String>();
        for (String nombre : numeros) {
            if (json == null || !json.path(nombre).isNumber()) campos.put(nombre, "Ingresa un número");
        }
        if (!campos.isEmpty()) throw new CamposInvalidos(campos);
        return jsonMapper.treeToValue(json, tipo);
    }

    private Usuario usuarioSesion(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Object value = request.getAttribute(AuthController.USUARIO_SESION);
        if (!(value instanceof Usuario usuario)) {
            error(response, HttpServletResponse.SC_UNAUTHORIZED, "Inicia sesión para continuar");
            return null;
        }
        return usuario;
    }

    private boolean esAdmin(Usuario usuario) {
        return "ADMIN".equalsIgnoreCase(usuario.getRol());
    }

    private boolean esJson(HttpServletRequest request) {
        return request.getContentType() != null
                && request.getContentType().toLowerCase().startsWith("application/json");
    }

    private void escribirJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        jsonMapper.writeValue(response.getOutputStream(), body);
    }

    private void error(HttpServletResponse response, int status, String message) throws IOException {
        escribirJson(response, status, Map.of("mensaje", message));
    }
}
