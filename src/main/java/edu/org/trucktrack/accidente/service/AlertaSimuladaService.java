package edu.org.trucktrack.accidente.service;

import edu.org.trucktrack.accidente.dto.AlertaSimuladaRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AlertaSimuladaService {
    private static final String MENSAJE =
            "SIMULACIÓN ECU 911: evento registrado localmente; no se envió ninguna comunicación real.";
    private final JdbcTemplate jdbc;

    public AlertaSimuladaService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> registrar(String username, AlertaSimuladaRequest request) {
        if ((request.latitud() == null) != (request.longitud() == null)) {
            throw new IllegalArgumentException("Debe enviar ambas coordenadas o ninguna");
        }
        jdbc.update("""
                INSERT INTO alertas_ecu911_simuladas (username, mensaje, latitud, longitud)
                VALUES (?, ?, ?, ?)
                """, username, MENSAJE, request.latitud(), request.longitud());
        return Map.of("simulada", true, "mensaje", MENSAJE);
    }
}
