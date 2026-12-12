
package edu.org.trucktrack.conductor.dto;

public record ConductorResponse(
        Long id,
        String placa,
        String conductor,
        String ruta,
        String estado
) {

}
