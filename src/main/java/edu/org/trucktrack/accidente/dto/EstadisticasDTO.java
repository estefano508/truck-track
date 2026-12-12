package edu.org.trucktrack.accidente.dto;

public record EstadisticasDTO(
        int totalAccidentes,
        long fallecidos,
        long lesionados,
        String naturalezaDatos
) {}
