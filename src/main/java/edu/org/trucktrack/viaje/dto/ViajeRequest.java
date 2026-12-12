package edu.org.trucktrack.viaje.dto;

public record ViajeRequest(
        String origen,
        String destino,
        double distanciaPrevistaKm,
        double combustiblePrevistoLitros,
        double kilometrajeInicio,
        String fotoInicio,
        String cargaDescripcion,
        String destinatarioNombre,
        String destinatarioTelefono
) {
}
