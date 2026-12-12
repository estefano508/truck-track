package edu.org.trucktrack.accidente.controller;

import edu.org.trucktrack.accidente.dto.AccidenteDTO;
import edu.org.trucktrack.accidente.dto.AlertaSimuladaRequest;
import edu.org.trucktrack.accidente.dto.AnalisisRutaRequest;
import edu.org.trucktrack.accidente.dto.EstadisticasDTO;
import edu.org.trucktrack.accidente.dto.RutaAnalisisDTO;
import edu.org.trucktrack.accidente.service.AccidenteService;
import edu.org.trucktrack.accidente.service.AlertaSimuladaService;
import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/accidentes")
public class AccidenteController {
    private final AccidenteService accidentes;
    private final AlertaSimuladaService alertas;

    public AccidenteController(AccidenteService accidentes, AlertaSimuladaService alertas) {
        this.accidentes = accidentes;
        this.alertas = alertas;
    }

    @GetMapping
    public List<AccidenteDTO> obtenerAccidentes() {
        return accidentes.obtenerTodos();
    }

    @GetMapping("/zona/{zona}")
    public List<AccidenteDTO> buscarPorZona(@PathVariable int zona) {
        return accidentes.buscarPorZona(zona);
    }

    @GetMapping("/cercanos")
    public List<AccidenteDTO> buscarCercanos(
            @RequestParam double latitud,
            @RequestParam double longitud,
            @RequestParam(defaultValue = "1000") double radioMetros) {
        return accidentes.buscarCercanos(latitud, longitud, radioMetros);
    }

    @GetMapping("/estadisticas")
    public EstadisticasDTO obtenerEstadisticas() {
        return accidentes.obtenerEstadisticas();
    }

    // Convierte los puntos de la petición al formato de las consultas espaciales.
    @PostMapping("/ruta")
    public RutaAnalisisDTO analizarRuta(@Valid @RequestBody AnalisisRutaRequest request) {
        List<double[]> puntos = request.puntos().stream()
                .map(p -> new double[]{p.longitud(), p.latitud()})
                .toList();
        return accidentes.analizarRuta(puntos, request.distanciaMetros());
    }

    // Registra la simulación asociada al usuario de la sesión.
    @PostMapping("/alerta-simulada")
    public Map<String, Object> simularAlerta(
            @Valid @RequestBody AlertaSimuladaRequest request,
            HttpServletRequest httpRequest) {
        var session = httpRequest.getSession(false);
        Object value = session == null ? null : session.getAttribute(AuthController.USUARIO_SESION);
        if (!(value instanceof Usuario usuario)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesión para registrar la simulación");
        }
        return alertas.registrar(usuario.getUsername(), request);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Map<String, String> manejarEntradaInvalida(
            IllegalArgumentException exception, HttpServletResponse response) {
        response.setStatus(HttpStatus.BAD_REQUEST.value());
        return Map.of("mensaje", exception.getMessage());
    }
}
