package edu.org.trucktrack.accidente.dto;

public record ZonaRiesgoDTO(
        double longitud,
        double latitud,
        int cantidad,
        int fallecidos,
        int lesionados,
        String nivel
) {}
