
package edu.org.trucktrack.conductor.mapper;

import edu.org.trucktrack.conductor.dto.ConductorResponse;
import edu.org.trucktrack.conductor.model.Conductor;

public class ConductorMapper {

    private ConductorMapper() {
        // Evita crear instancias de esta clase.
    }

    public static ConductorResponse desdeModelo(Conductor conductor) {

        return new ConductorResponse(
                conductor.id(),
                conductor.placa(),
                conductor.conductor(),
                conductor.ruta(),
                conductor.estado()
        );
    }
}
