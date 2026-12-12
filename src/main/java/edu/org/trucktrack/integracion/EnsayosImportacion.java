package edu.org.trucktrack.integracion;

import static edu.org.trucktrack.integracion.XmlConductores.*;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;

@Service
class EnsayosImportacion {
    record Ensayo(UUID id, String archivo, Instant iniciado, String modo, boolean sinGuardar, String estado,
                  long csvBytes, long solicitudBytes, long respuestaBytes, long soapHttpMs,
                  Long sobrecargaEstimadaMs, long totalMs, Map<String, Long> resultado, String error, boolean timeout,
                  ImportacionCsvService.Progreso progreso) {
        Ensayo conSeguimiento(long tiempoMs, ImportacionCsvService.Progreso avance) {
            return new Ensayo(id, archivo, iniciado, modo, sinGuardar, estado, csvBytes, solicitudBytes,
                    respuestaBytes, soapHttpMs, sobrecargaEstimadaMs, tiempoMs, resultado, error, timeout, avance);
        }
    }

    private final Map<UUID, Ensayo> historial = new LinkedHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ImportacionCsvService servicio;
    private final ConductoresSoapClient cliente;
    private UUID activo;
    private long inicioActivo;

    EnsayosImportacion(ImportacionCsvService servicio, ConductoresSoapClient cliente) {
        this.servicio = servicio;
        this.cliente = cliente;
    }

    // Conserva las últimas ejecuciones, incluidas las canceladas o fallidas, sin retener los CSV.
    synchronized Ensayo iniciar(String archivo, byte[] bytes, ImportacionCsvService.Opciones opciones) {
        if (activo != null) throw new IllegalArgumentException("Ya hay una importación en curso");
        if (bytes.length == 0 || bytes.length > ImportacionCsvService.MAX_BYTES) {
            throw new IllegalArgumentException("El CSV debe tener entre 1 byte y 24 MiB");
        }
        UUID id = UUID.randomUUID();
        String modo = opciones.lotes() ? "Lotes" : "Línea base";
        Ensayo ensayo = new Ensayo(id, archivo, Instant.now(), modo, opciones.sinGuardar(), "En curso", bytes.length,
                0, 0, 0, null, 0, Map.of(), null, false, null);
        if (historial.size() >= 40) historial.remove(historial.keySet().iterator().next());
        historial.put(id, ensayo);
        activo = id;
        long inicio = System.nanoTime();
        inicioActivo = inicio;
        servicio.reservar(id);
        executor.execute(() -> ejecutar(ensayo, bytes, opciones, inicio));
        return ensayo;
    }

    synchronized List<Ensayo> listar() {
        return historial.values().stream().map(ensayo -> {
            if (!ensayo.id().equals(activo)) return ensayo;
            return ensayo.conSeguimiento(ConductoresSoapClient.elapsed(inicioActivo), servicio.progreso(ensayo.id()));
        }).toList().reversed();
    }

    synchronized void cancelar(UUID id) {
        if (!id.equals(activo)) throw new IllegalArgumentException("La ejecución ya terminó o no existe");
        servicio.cancelar(id);
    }

    private void ejecutar(Ensayo ensayo, byte[] bytes, ImportacionCsvService.Opciones opciones, long inicio) {
        Ensayo finalizado;
        try {
            Element solicitud = raiz(NS, "importarConductoresCSVRequest");
            agregar(solicitud, "csv", Base64.getEncoder().encodeToString(bytes));
            agregar(solicitud, "prueba", opciones.prueba());
            agregar(solicitud, "sinGuardar", opciones.sinGuardar());
            agregar(solicitud, "lotes", opciones.lotes());
            agregar(solicitud, "ejecucion", ensayo.id());
            var envio = cliente.enviar("importarConductoresCSV", solicitud);
            Map<String, Long> resultado = new LinkedHashMap<>();
            if (envio.respuesta() != null) {
                for (String campo : List.of("recibidos", "registrados", "duplicados", "rechazados", "lecturaMs",
                        "insercionMs", "totalServidorMs", "heapMaxBytes", "cpuHiloMs")) {
                    resultado.put(campo, Long.valueOf(texto(envio.respuesta(), campo)));
                }
            }
            boolean timeout = envio.timeout() || ImportacionCsvService.TIEMPO_AGOTADO.equals(envio.error());
            String estado = envio.error() == null ? "Completada"
                    : "Importación cancelada".equals(envio.error()) ? "Cancelada" : timeout ? "Timeout" : "Error";
            Long sobrecarga = resultado.containsKey("totalServidorMs")
                    ? Math.max(0, envio.httpMs() - resultado.get("totalServidorMs")) : null;
            finalizado = new Ensayo(ensayo.id(), ensayo.archivo(), ensayo.iniciado(), ensayo.modo(), ensayo.sinGuardar(), estado,
                    bytes.length, envio.solicitudBytes(), envio.respuestaBytes(), envio.httpMs(), sobrecarga,
                    ConductoresSoapClient.elapsed(inicio), resultado, envio.error(), timeout, null);
        } catch (RuntimeException ex) {
            finalizado = new Ensayo(ensayo.id(), ensayo.archivo(), ensayo.iniciado(), ensayo.modo(), ensayo.sinGuardar(), "Error",
                    bytes.length, 0, 0, 0, null, ConductoresSoapClient.elapsed(inicio), Map.of(),
                    "No se pudo preparar el ensayo", false, null);
        }
        synchronized (this) {
            if (finalizado.error() != null) servicio.cancelar(ensayo.id());
            finalizado = finalizado.conSeguimiento(finalizado.totalMs(), servicio.progreso(ensayo.id()));
            servicio.liberar(ensayo.id());
            historial.put(ensayo.id(), finalizado);
            activo = null;
        }
    }

    @PreDestroy
    void cerrar() { executor.shutdownNow(); }
}
