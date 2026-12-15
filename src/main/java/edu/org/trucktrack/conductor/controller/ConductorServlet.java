package edu.org.trucktrack.conductor.controller;

import edu.org.trucktrack.validacion.service.CamposInvalidos;
import edu.org.trucktrack.conductor.mapper.ConductorMapper;
import edu.org.trucktrack.conductor.dto.ConductorResponse;
import edu.org.trucktrack.conductor.dto.ConductorRequest;
import edu.org.trucktrack.conductor.model.Conductor;
import edu.org.trucktrack.conductor.service.ConductorService;
import edu.org.trucktrack.conductor.service.ConductorNoEncontradoException;
import edu.org.trucktrack.conductor.service.ConductorDuplicadoException;
import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Controlador HTTP mediante un Servlet clásico.
 * Atiende las operaciones CRUD de conductores.
 *
 * GET: consultar conductores.
 * POST: registrar conductores.
 * PUT: actualizar conductores.
 * DELETE: eliminar conductores.
 */
public class ConductorServlet extends HttpServlet {

    private final ConductorService conductorService;
    private final JsonMapper jsonMapper;

    public ConductorServlet(
            ConductorService conductorService,
            JsonMapper jsonMapper) {

        this.conductorService = conductorService;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        if (!autorizarAdministrador(request, response)) return;
        try {

            Long id = leerId(request);

            if (id == null) {

                int pagina = request.getParameter("pagina") == null ? 0 : Integer.parseInt(request.getParameter("pagina"));
                int limite = request.getParameter("limite") == null ? 20 : Integer.parseInt(request.getParameter("limite"));
                var resultado = conductorService.listarConductores(request.getParameter("placa"),
                        request.getParameter("ruta"), request.getParameter("estado"), pagina, limite);
                var respuestas = resultado.filas().stream().map(ConductorMapper::desdeModelo).toList();
                response.setHeader("X-Total-Count", Long.toString(resultado.total()));
                response.setHeader("X-Total-Conductores", Long.toString(resultado.total()));

                escribirJson(
                        response,
                        HttpServletResponse.SC_OK,
                        respuestas
                );

            } else {

                Conductor conductor =
                        conductorService.obtenerConductor(id);

                escribirJson(
                        response,
                        HttpServletResponse.SC_OK,
                        ConductorMapper.desdeModelo(conductor)
                );
            }

        } catch (RuntimeException e) {
            responderError(response, e);
        }
    }


    // ==========================================================
    // POST -> crear un conductor nuevo
    // ==========================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        if (!autorizarAdministrador(request, response)) return;
        try {

            // POST se utiliza sin ID.
            if (leerId(request) != null) {

                response.setHeader(
                        "Allow",
                        "GET, PUT, DELETE"
                );

                escribirError(
                        response,
                        HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                        "Para crear use POST /api/conductores sin ID"
                );

                return;
            }

            if (!esJson(request)) {

                escribirError(
                        response,
                        HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE,
                        "Envíe el cuerpo en JSON (Content-Type: application/json)"
                );

                return;
            }

            ConductorRequest datos =
                    jsonMapper.readValue(
                            request.getInputStream(),
                            ConductorRequest.class
                    );

            Conductor creado =
                    conductorService.registrarConductor(datos);

            response.setHeader("Location", "/api/conductores/" + creado.id());
            ConductorResponse respuesta =
                    ConductorMapper.desdeModelo(creado);

            escribirJson(
                    response,
                    HttpServletResponse.SC_CREATED,
                    respuesta
            );

        } catch (JacksonException e) {

            escribirError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "El JSON enviado no es válido"
            );

        } catch (RuntimeException e) {
            responderError(response, e);
        }
    }

    // ==========================================================
    // PUT -> actualizar un conductor por ID
    // ==========================================================

    @Override
    protected void doPut(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        if (!autorizarAdministrador(request, response)) return;
        try {

            Long id = leerId(request);

            if (id == null) {

                escribirError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Indique el ID: PUT /api/conductores/{id}"
                );

                return;
            }

            if (!esJson(request)) {

                escribirError(
                        response,
                        HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE,
                        "Envíe el cuerpo en JSON (Content-Type: application/json)"
                );

                return;
            }

            ConductorRequest datos =
                    jsonMapper.readValue(
                            request.getInputStream(),
                            ConductorRequest.class
                    );

            Conductor actualizado =
                    conductorService.actualizarConductor(id, datos);

            ConductorResponse respuesta =
                    ConductorMapper.desdeModelo(actualizado);

            escribirJson(
                    response,
                    HttpServletResponse.SC_OK,
                    respuesta
            );

        } catch (JacksonException e) {

            escribirError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "El JSON enviado no es válido"
            );

        } catch (RuntimeException e) {
            responderError(response, e);
        }
    }

    // ==========================================================
    // DELETE -> eliminar un conductor por ID
    // ==========================================================

    @Override
    protected void doDelete(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        if (!autorizarAdministrador(request, response)) return;
        try {

            Long id = leerId(request);

            if (id == null) {

                escribirError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Indique el ID: DELETE /api/conductores/{id}"
                );

                return;
            }

            conductorService.eliminarConductor(id);

            response.setStatus(
                    HttpServletResponse.SC_NO_CONTENT
            );

        } catch (RuntimeException e) {
            responderError(response, e);
        }
    }

    // ==========================================================
    // MÉTODOS DE APOYO
    // ==========================================================

    private boolean autorizarAdministrador(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        Object valor = request.getAttribute(AuthController.USUARIO_SESION);
        if (!(valor instanceof Usuario usuario)) {
            escribirError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Inicia sesión para continuar");
            return false;
        }
        if (!"ADMIN".equalsIgnoreCase(usuario.getRol())) {
            escribirError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Esta operación requiere permisos de administrador");
            return false;
        }
        return true;
    }

    // Extrae el ID de la URL.
    // /api/conductores -> null
    // /api/conductores/5 -> 5

    private Long leerId(HttpServletRequest request) {

        String pathInfo = request.getPathInfo();

        if (pathInfo == null || pathInfo.equals("/")) {
            return null;
        }

        try {

            String valor = pathInfo.substring(1);

            return Long.valueOf(valor);

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "El ID debe ser un número: " + pathInfo.substring(1)
            );
        }
    }

    // Comprueba que la petición utilice JSON.

    private boolean esJson(HttpServletRequest request) {

        String contentType = request.getContentType();

        return contentType != null
                && contentType.toLowerCase()
                .startsWith("application/json");
    }

    // Traduce las excepciones a códigos de respuesta HTTP.

    private void responderError(
            HttpServletResponse response,
            RuntimeException e) throws IOException {

        if (e instanceof CamposInvalidos error) {
            escribirJson(response, 400, Map.of("mensaje", error.getMessage(), "campos", error.campos()));
        } else if (e instanceof ConductorNoEncontradoException) {

            escribirError(
                    response,
                    HttpServletResponse.SC_NOT_FOUND,
                    e.getMessage()
            );

        } else if (e instanceof ConductorDuplicadoException) {

            escribirJson(response, 409, Map.of("mensaje", e.getMessage(), "campos", Map.of("placa", e.getMessage())));

        } else if (e instanceof IllegalArgumentException) {

            escribirError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );

        } else {

            log("Error inesperado en ConductorServlet", e);

            escribirError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Error interno del servidor"
            );
        }
    }

    // Convierte un objeto Java en una respuesta JSON.

    private void escribirJson(
            HttpServletResponse response,
            int codigo,
            Object contenido) throws IOException {

        response.setStatus(codigo);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        jsonMapper.writeValue(
                response.getOutputStream(),
                contenido
        );
    }

    // Construye una respuesta JSON de error.

    private void escribirError(
            HttpServletResponse response,
            int codigo,
            String mensaje) throws IOException {

        escribirJson(
                response,
                codigo,
                Map.of("mensaje", mensaje)
        );
    }
}
