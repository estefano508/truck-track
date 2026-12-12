package edu.org.trucktrack.accidente.dto;

import java.util.List;

public record RutaAnalisisDTO(
        int accidentesCercanos,
        int fallecidos,
        int lesionados,
        List<AccidenteDTO> accidentes,
        List<ZonaRiesgoDTO> zonasRiesgo
) {}
