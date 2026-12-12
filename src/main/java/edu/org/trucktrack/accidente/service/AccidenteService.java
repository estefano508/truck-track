package edu.org.trucktrack.accidente.service;

import edu.org.trucktrack.accidente.dto.AccidenteDTO;
import edu.org.trucktrack.accidente.dto.EstadisticasDTO;
import edu.org.trucktrack.accidente.dto.RutaAnalisisDTO;
import edu.org.trucktrack.accidente.dto.ZonaRiesgoDTO;
import edu.org.trucktrack.accidente.repository.AccidenteRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AccidenteService {
    private final AccidenteRepository repository;

    public AccidenteService(AccidenteRepository repository) {
        this.repository = repository;
    }

    public List<AccidenteDTO> obtenerTodos() {
        return repository.findAll();
    }

    public List<AccidenteDTO> buscarPorZona(int zona) {
        if (zona != 1 && zona != 2) throw new IllegalArgumentException("La zona debe ser 1 (rural) o 2 (urbana)");
        return repository.findByZona(zona);
    }

    public List<AccidenteDTO> buscarCercanos(double latitud, double longitud, double radioMetros) {
        validarCoordenadas(latitud, longitud);
        if (radioMetros < 1 || radioMetros > 50000) throw new IllegalArgumentException("El radio debe estar entre 1 y 50000 metros");
        return repository.findNear(latitud, longitud, radioMetros);
    }

    // Consolida los accidentes y las zonas de riesgo alrededor del trayecto.
    public RutaAnalisisDTO analizarRuta(List<double[]> puntos, double distanciaMetros) {
        if (puntos == null || puntos.size() < 2) throw new IllegalArgumentException("La ruta debe contener al menos dos puntos");
        if (distanciaMetros < 1 || distanciaMetros > 5000) throw new IllegalArgumentException("La distancia debe estar entre 1 y 5000 metros");
        String wkt = puntosToLineString(puntos);
        List<AccidenteDTO> accidentes = repository.findNearRoute(wkt, distanciaMetros);
        List<ZonaRiesgoDTO> zonas = repository.findRiskZonesNearRoute(wkt, distanciaMetros);
        return new RutaAnalisisDTO(accidentes.size(),
                accidentes.stream().mapToInt(AccidenteDTO::fallecidos).sum(),
                accidentes.stream().mapToInt(AccidenteDTO::lesionados).sum(),
                accidentes, zonas);
    }

    public int contar() {
        return repository.count();
    }

    public EstadisticasDTO obtenerEstadisticas() {
        return repository.estadisticas();
    }

    private String puntosToLineString(List<double[]> puntos) {
        StringBuilder wkt = new StringBuilder("LINESTRING(");
        for (int i = 0; i < puntos.size(); i++) {
            double[] punto = puntos.get(i);
            if (punto.length != 2) throw new IllegalArgumentException("Cada punto debe contener longitud y latitud");
            double longitud = punto[0], latitud = punto[1];
            validarCoordenadas(latitud, longitud);
            if (i > 0) wkt.append(", ");
            wkt.append(longitud).append(' ').append(latitud);
        }
        return wkt.append(')').toString();
    }

    private void validarCoordenadas(double latitud, double longitud) {
        if (latitud < -90 || latitud > 90 || longitud < -180 || longitud > 180) {
            throw new IllegalArgumentException("Coordenadas fuera del rango geográfico permitido");
        }
    }
}
