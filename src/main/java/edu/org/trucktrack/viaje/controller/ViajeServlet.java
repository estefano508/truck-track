package edu.org.trucktrack.viaje.controller;

import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.viaje.dto.AlertaRequest;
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

public class ViajeServlet extends HttpServlet {
    private final ViajeService service;
    private final JsonMapper jsonMapper;

    public ViajeServlet(ViajeService service, JsonMapper jsonMapper) {
        this.service = service;
        this.jsonMapper = jsonMapper;
    }

    // Consulta los viajes y las notificaciones visibles.
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Usuario usuario = usuarioSesion(request, response);
        if (usuario == null) return;
        String path = request.getPathInfo();
        if ("/notificaciones".equals(path)) {
            escribirJson(response, HttpServletResponse.SC_OK,
                    service.notificaciones(usuario.getUsername(), esAdmin(usuario)));
            return;
        }
        if (path == null || "/".equals(path)) {
            escribirJson(response, HttpServletResponse.SC_OK,
                    service.listar(usuario.getUsername(), esAdmin(usuario)));
            return;
        }
        error(response, HttpServletResponse.SC_NOT_FOUND, "Recurso no encontrado");
    }

    // Despacha las operaciones de viaje autorizadas para conductores.
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Usuario usuario = usuarioSesion(request, response);
        if (usuario == null) return;
        if (esAdmin(usuario)) {
            error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Solo los conductores pueden registrar o actualizar recorridos");
            return;
        }
        try {
            if (!esJson(request)) {
                error(response, HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE, "Envíe los datos en formato JSON");
                return;
            }
            String path = request.getPathInfo();
            if (path == null || "/".equals(path)) {
                var viaje = service.crear(jsonMapper.readValue(request.getInputStream(), ViajeRequest.class),
                        usuario.getUsername(), usuario.getNombreCompleto());
                escribirJson(response, HttpServletResponse.SC_CREATED, viaje);
                return;
            }
            String[] partes = path.substring(1).split("/");
            if (partes.length != 2) {
                error(response, HttpServletResponse.SC_NOT_FOUND, "Recurso no encontrado");
                return;
            }
            long id = Long.parseLong(partes[0]);
            switch (partes[1]) {
                case "finalizar" -> escribirJson(response, HttpServletResponse.SC_OK,
                        service.finalizar(id, jsonMapper.readValue(request.getInputStream(), FinalizarViajeRequest.class),
                                usuario.getUsername(), false));
                case "combustible" -> {
                    service.combustible(id, jsonMapper.readValue(request.getInputStream(), CombustibleRequest.class),
                            usuario.getUsername(), false);
                    response.setStatus(HttpServletResponse.SC_NO_CONTENT);
                }
                case "alerta" -> {
                    service.alerta(id, jsonMapper.readValue(request.getInputStream(), AlertaRequest.class),
                            usuario.getUsername(), false);
                    response.setStatus(HttpServletResponse.SC_CREATED);
                }
                default -> error(response, HttpServletResponse.SC_NOT_FOUND, "Recurso no encontrado");
            }
        } catch (JacksonException | NumberFormatException e) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, "Los datos enviados no son válidos");
        } catch (IllegalArgumentException e) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (RuntimeException e) {
            log("Error al procesar solicitud de viajes", e);
            error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "No se pudo procesar la solicitud");
        }
    }

    private Usuario usuarioSesion(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthController.USUARIO_SESION);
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
