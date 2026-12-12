package edu.org.trucktrack.viaje.dto;

import java.time.LocalDateTime;

public record ViajeResponse(
        long id,
        String conductorUsername,
        String conductorNombre,
        String origen,
        String destino,
        double distanciaPrevistaKm,
        double combustiblePrevistoLitros,
        double kilometrajeInicio,
        Double kilometrajeFinal,
        Double kilometrajeReal,
        String cargaDescripcion,
        String destinatarioNombre,
        String destinatarioTelefono,
        String estado,
        double litrosCargados,
        double gastoCombustible,
        LocalDateTime fechaInicio,
        LocalDateTime fechaFinal
) {
}
