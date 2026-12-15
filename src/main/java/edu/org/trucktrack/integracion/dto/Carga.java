package edu.org.trucktrack.integracion.dto;

import edu.org.trucktrack.integracion.model.ConductorExterno;

import java.time.LocalDateTime;
import java.util.List;

// El mismo resumen se entrega al simulador y al historial administrativo.
public record Carga(long id, String archivo, String sistema, LocalDateTime inicio, String estado,
                    int total, int insertadas, int duplicadas, int rechazadas) {
    public int procesadas() { return insertadas + duplicadas + rechazadas; }
    public record ErrorFila(int linea, String tipo, String mensaje) {}
    public record Lote(long cargaId, String archivo, int total, int primeraLinea, List<ConductorExterno> filas) {}
    public record Resultado(Carga carga, List<ErrorFila> errores) {}
}
