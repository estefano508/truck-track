package edu.org.trucktrack.accidente.repository;

import edu.org.trucktrack.accidente.dto.AccidenteDTO;
import edu.org.trucktrack.accidente.dto.EstadisticasDTO;
import edu.org.trucktrack.accidente.dto.ZonaRiesgoDTO;

import java.util.List;

public interface AccidenteRepository {
    List<AccidenteDTO> findAll();
    List<AccidenteDTO> findByZona(int zona);
    List<AccidenteDTO> findNear(double latitud, double longitud, double radioMetros);
    List<AccidenteDTO> findNearRoute(String wktLinea, double distanciaMetros);
    List<ZonaRiesgoDTO> findRiskZonesNearRoute(String wktLinea, double distanciaMetros);
    int count();
    EstadisticasDTO estadisticas();
}
