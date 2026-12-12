
package edu.org.trucktrack.conductor.dto;

public record ConductorRequest(
        String placa,
        String conductor,
        String ruta,
        String estado
) {
}

