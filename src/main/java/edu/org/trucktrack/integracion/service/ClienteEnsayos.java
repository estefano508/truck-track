package edu.org.trucktrack.integracion.service;

import java.util.Map;
import java.util.UUID;

// Los ensayos solo requieren métricas. El transporte y el XML pertenecen al adaptador.
public interface ClienteEnsayos {
    record Medicion(Map<String, Long> metricas, long httpMs, long solicitudBytes,
                    long respuestaBytes, String error, boolean timeout) {}

    Medicion importar(UUID id, byte[] archivo, ImportacionCsvService.Opciones opciones);
}
