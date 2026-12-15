package edu.org.trucktrack.viaje.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// El listado omite el contenido de las facturas para no descargar archivos por cada fila.
public record CargaResponse(long id, BigDecimal litros, BigDecimal precio, LocalDateTime fecha, boolean conFactura) {}
