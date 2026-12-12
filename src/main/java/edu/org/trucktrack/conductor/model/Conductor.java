
package edu.org.trucktrack.conductor.model;

public record Conductor(
        Long id,
        String placa,
        String conductor,
        String ruta,
        String estado
) {
}
