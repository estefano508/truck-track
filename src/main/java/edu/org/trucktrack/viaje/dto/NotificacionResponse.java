package edu.org.trucktrack.viaje.dto;

import java.time.LocalDateTime;

public record NotificacionResponse(
        long id,
        long viajeId,
        String conductorUsername,
        String mensaje,
        Double latitud,
        Double longitud,
        LocalDateTime fecha
) {
}
