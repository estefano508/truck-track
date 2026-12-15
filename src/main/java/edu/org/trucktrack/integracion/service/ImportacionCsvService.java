package edu.org.trucktrack.integracion.service;

import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.repository.ConductorExternoRepository;

import java.io.IOException;
import java.io.StringReader;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.csv.DuplicateHeaderMode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ImportacionCsvService {
    public static final int MAX_BYTES = 24 * 1024 * 1024;
    public static final int MAX_FILAS = 500_000;
    public static final int SEGUNDOS = 180;
    public static final String TIEMPO_AGOTADO = "Tiempo límite de procesamiento agotado";
    private static final int TAMANO_LOTE = 500;
    private static final Set<String> COMPLETO = Set.of("id", "placa", "nombre", "apellido", "cedula", "correo");
    private static final Set<String> ABREVIADO = Set.of("cedula", "nombre_completo", "correo");
    private static final CSVFormat FORMATO = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
            .setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW).setTrim(true).get();

    public record Opciones(boolean prueba, boolean sinGuardar, boolean lotes) {}
    public record Progreso(int porcentaje, int recibidos, int registrados, int duplicados, int rechazados,
                    Double ramPorcentaje, Map<String, Integer> motivos) {}
    public record Resultado(int recibidos, int registrados, int duplicados, int rechazados,
                     long csvBytes, long lecturaMs, long insercionMs, long totalServidorMs,
                     long heapMaxBytes, long cpuHiloMs, boolean sinGuardar) {}
    public static final class Cancelada extends IllegalArgumentException {
        Cancelada() { super("Importación cancelada"); }
    }

    private final ConductorExternoService conductores;
    private final ConductorExternoRepository repository;
    private final TransactionTemplate transaction;
    private final Semaphore turno = new Semaphore(1);
    private final ConcurrentHashMap<UUID, Reserva> reservas = new ConcurrentHashMap<>();

    private static final class Reserva {
        final AtomicBoolean cancelada = new AtomicBoolean();
        volatile Progreso progreso;
    }

    public ImportacionCsvService(ConductorExternoService conductores, ConductorExternoRepository repository,
                         PlatformTransactionManager manager) {
        this.conductores = conductores;
        this.repository = repository;
        this.transaction = new TransactionTemplate(manager);
        transaction.setTimeout(SEGUNDOS);
    }

    // Comparte la señal de cancelación entre el cliente REST y el servidor SOAP local.
    public void reservar(UUID id) { reservas.put(id, new Reserva()); }
    public void liberar(UUID id) { reservas.remove(id); }
    public void cancelar(UUID id) {
        Reserva reserva = reservas.get(id);
        if (reserva != null) reserva.cancelada.set(true);
    }

    public Progreso progreso(UUID id) {
        Reserva reserva = reservas.get(id);
        return reserva == null ? null : reserva.progreso;
    }

    public Resultado importar(byte[] bytes, UUID id, Opciones opciones) {
        if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new IllegalArgumentException("Tamaño CSV fuera del límite");
        Reserva reserva = id == null ? new Reserva() : reservas.get(id);
        if (reserva == null) throw new IllegalArgumentException("La ejecución del intermediario ya terminó");
        if (!turno.tryAcquire()) throw new IllegalArgumentException("Ya hay una importación en curso");
        long inicio = System.nanoTime();
        var hilo = ManagementFactory.getThreadMXBean();
        long cpuInicial = hilo.isCurrentThreadCpuTimeSupported() ? hilo.getCurrentThreadCpuTime() : -1;
        try {
            Medicion m = transaction.execute(estado -> {
                Medicion avance = procesar(bytes, opciones, reserva, inicio);
                verificar(reserva.cancelada, inicio);
                if (opciones.sinGuardar()) estado.setRollbackOnly();
                return avance;
            });
            long cpuFinal = cpuInicial < 0 ? -1 : hilo.getCurrentThreadCpuTime();
            return new Resultado(m.recibidos, m.registrados, m.duplicados,
                    m.rechazados, bytes.length, ms(m.lectura), ms(m.insercion), ms(System.nanoTime() - inicio),
                    m.heapMax, cpuFinal < 0 ? -1 : ms(cpuFinal - cpuInicial), opciones.sinGuardar());
        } finally {
            turno.release();
        }
    }

    // Procesa el CSV en orden y conserva como máximo un lote de objetos validados.
    private Medicion procesar(byte[] bytes, Opciones opciones, Reserva reserva, long inicio) {
        Medicion m = new Medicion();
        List<ConductorExterno> lote = new ArrayList<>(TAMANO_LOTE);
        Set<String> placasLote = new HashSet<>();
        long lectura = System.nanoTime();
        try {
            verificar(reserva.cancelada, inicio);
            String texto = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (texto.startsWith("\uFEFF")) texto = texto.substring(1);
            try (var parser = FORMATO.parse(new StringReader(texto))) {
                Set<String> cabecera = parser.getHeaderMap().keySet();
                boolean abreviado = cabecera.equals(ABREVIADO);
                if (!cabecera.equals(COMPLETO) && !(abreviado && opciones.prueba())) {
                    throw new IllegalArgumentException("Cabecera inválida. El formato abreviado requiere datos de prueba");
                }
                Iterator<CSVRecord> filas = parser.iterator();
                m.lectura += System.nanoTime() - lectura;
                m.publicar(reserva);
                while (true) {
                    verificar(reserva.cancelada, inicio);
                    lectura = System.nanoTime();
                    CSVRecord fila = filas.hasNext() ? filas.next() : null;
                    m.lectura += System.nanoTime() - lectura;
                    if (fila == null) break;
                    if (m.recibidos == MAX_FILAS) throw new IllegalArgumentException("CSV excede el límite de filas");
                    m.recibidos++;
                    m.porcentaje = (int) Math.min(98, fila.getCharacterPosition() * 100 / texto.length());
                    ConductorExterno conductor;
                    try {
                        conductor = conductores.validar(convertir(fila, abreviado), opciones.prueba());
                    } catch (IllegalArgumentException ex) {
                        m.rechazados++;
                        m.motivos.merge(ex.getMessage(), 1, Integer::sum);
                        if (m.recibidos % 100 == 0) m.publicar(reserva);
                        continue;
                    }
                    if (conductor.placa().isEmpty()) {
                        long asignacion = System.nanoTime();
                        conductor = new ConductorExterno(conductor.id(), repository.placaPrueba(placasLote), conductor.nombre(),
                                conductor.apellido(), conductor.cedula(), conductor.correo());
                        m.insercion += System.nanoTime() - asignacion;
                    }
                    lote.add(conductor);
                    if (opciones.lotes()) placasLote.add(conductor.placa());
                    if (!opciones.lotes() || lote.size() == TAMANO_LOTE) {
                        guardar(lote, opciones, m);
                        placasLote.clear();
                    }
                    if (m.recibidos % 100 == 0) m.publicar(reserva);
                }
                guardar(lote, opciones, m);
                m.porcentaje = 99;
                return m;
            }
        } catch (IOException | java.io.UncheckedIOException ex) {
            throw new IllegalArgumentException("CSV mal formado o codificación distinta de UTF-8", ex);
        } finally {
            m.publicar(reserva);
        }
    }

    private void guardar(List<ConductorExterno> lote, Opciones opciones, Medicion m) {
        if (lote.isEmpty()) return;
        long insercion = System.nanoTime();
        int registrados = opciones.lotes() ? repository.insertarLote(lote) : repository.insertar(lote.getFirst());
        m.registrados += registrados;
        m.duplicados += lote.size() - registrados;
        m.insercion += System.nanoTime() - insercion;
        lote.clear();
    }

    // El último término se usa como apellido y los anteriores como nombres.
    public static ConductorExterno convertir(CSVRecord fila, boolean abreviado) {
        if (!fila.isConsistent()) throw new IllegalArgumentException("Número de columnas inválido");
        if (!abreviado) {
            return new ConductorExterno(fila.get("id"), fila.get("placa"), fila.get("nombre"),
                    fila.get("apellido"), fila.get("cedula"), fila.get("correo"));
        }
        String completo = fila.get("nombre_completo").strip();
        String[] partes = completo.split("(?U)\\s+");
        if (partes.length < 2) throw new IllegalArgumentException("Nombre completo requiere dos términos");
        return new ConductorExterno("", "", String.join(" ", java.util.Arrays.copyOf(partes, partes.length - 1)),
                partes[partes.length - 1], fila.get("cedula"), fila.get("correo"));
    }

    private static void verificar(AtomicBoolean cancelada, long inicio) {
        if (cancelada.get()) throw new Cancelada();
        if (System.nanoTime() - inicio >= Duration.ofSeconds(SEGUNDOS).toNanos()) {
            throw new IllegalArgumentException(TIEMPO_AGOTADO);
        }
    }

    private static long ms(long nanos) { return Duration.ofNanos(nanos).toMillis(); }

    private static final class Medicion {
        int porcentaje, recibidos, registrados, duplicados, rechazados;
        long lectura, insercion, heapMax;
        final Map<String, Integer> motivos = new LinkedHashMap<>();

        void publicar(Reserva reserva) {
            var heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            heapMax = Math.max(heapMax, heap.getUsed());
            Double ramPorcentaje = heap.getMax() > 0 ? 100.0 * heapMax / heap.getMax() : null;
            reserva.progreso = new Progreso(porcentaje, recibidos, registrados, duplicados, rechazados,
                    ramPorcentaje, Map.copyOf(motivos));
        }
    }
}
