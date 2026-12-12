package edu.org.trucktrack.accidente.dto;

public record AccidenteDTO(
        String id,
        double longitud,
        double latitud,
        Integer mes,
        Integer diaSemana,
        Integer franjaHoraria,
        String codigoCanton,
        String codigoParroquia,
        Integer zona,
        Integer tipoSiniestro,
        String causaCodigo,
        int fallecidos,
        int lesionados
) {}
