package edu.org.trucktrack.integracion;

import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

// El muestreo del pool no toma conexiones del propio pool.
record MedicionSimulador(Connection db, HikariDataSource fuente, int puerto, String secreto) {
    private static final Path DIR = Path.of("target", "saturacion");
    private static final JsonMapper JSON = new JsonMapper();

    void ejecutar() throws Exception {
        Files.createDirectories(DIR);
        medir("A", 1);
        double cien = medir("B100", 100);
        double mil = medir("B1000", 1000);
        int mejor = cien < mil ? 100 : 1000;
        medir("C", mejor);
        medir("D", mejor);
        compararIndices();
    }

    private double medir(String caso, int lote) throws Exception {
        Path archivo = DIR.resolve(caso + ".json");
        var proceso = new ProcessBuilder("node", "tests/saturacion.mjs", Integer.toString(puerto),
                caso, Integer.toString(lote), archivo.toAbsolutePath().toString());
        proceso.directory(Path.of("frontend").toFile());
        proceso.environment().put("TRUCKTRACK_TEST_KEY", secreto);
        proceso.redirectErrorStream(true).redirectOutput(DIR.resolve(caso + ".log").toFile());
        var pico = new AtomicInteger();
        var cola = new AtomicInteger();
        var pool = fuente.getHikariPoolMXBean();
        System.out.println("INICIO " + caso);
        try (var reloj = Executors.newSingleThreadScheduledExecutor()) {
            reloj.scheduleAtFixedRate(() -> {
                pico.accumulateAndGet(pool.getActiveConnections(), Math::max);
                cola.accumulateAndGet(pool.getThreadsAwaitingConnection(), Math::max);
            }, 0, 5, TimeUnit.MILLISECONDS);
            var hijo = proceso.start();
            if (!hijo.waitFor(32, TimeUnit.MINUTES)) {
                hijo.destroyForcibly();
                fail("Se agotó el plazo del navegador");
            }
            assertEquals(0, hijo.exitValue(), () -> "Ver target/saturacion/" + caso + ".log");
        }
        var datos = (tools.jackson.databind.node.ObjectNode) JSON.readTree(Files.readString(archivo));
        datos.put("maximoPool", fuente.getMaximumPoolSize());
        datos.put("activasPico", pico.get());
        datos.put("esperandoPico", cola.get());
        datos.put("postgres", db.getMetaData().getDatabaseProductVersion());
        int altas = 0, dup = 0, fallos = 0;
        for (var sesion : datos.path("sesiones")) {
            try (var ps = db.prepareStatement("SELECT * FROM cargas_importacion WHERE id=?")) {
                ps.setLong(1, sesion.path("id").asLong());
                try (var rs = ps.executeQuery()) {
                    assertTrue(rs.next());
                    assertEquals("COMPLETADA",rs.getString("estado"));
                    altas += rs.getInt("insertadas");
                    dup += rs.getInt("duplicadas");
                    fallos += rs.getInt("rechazadas");
                }
            }
        }
        datos.put("altas",altas);
        datos.put("duplicadas",dup);
        datos.put("rechazadas",fallos);
        Files.writeString(archivo, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(datos));
        System.out.println("MEDICION " + datos);
        assertEquals(caso.equals("C") ? 250 : 0, dup);
        assertEquals(caso.equals("C") ? 750 : 0, fallos);
        assertEquals(datos.path("filas").asInt(), altas + dup + fallos);
        return datos.path("ms").asDouble();
    }

    private void compararIndices() throws Exception {
        // Se copia una muestra en una tabla temporal sin restricciones ni índices heredados.
        try (var st = db.createStatement()) {
            st.execute("CREATE TEMP TABLE muestra AS SELECT * FROM conductores_externos ORDER BY clave LIMIT 50000");
            String cedula;
            try (var rs = st.executeQuery("SELECT cedula FROM muestra ORDER BY clave OFFSET 49999 LIMIT 1")) {
                assertTrue(rs.next());
                cedula = rs.getString(1);
            }
            st.execute("ANALYZE muestra");
            for (String modo : List.of("sin", "con")) {
                if (modo.equals("con")) st.execute("CREATE INDEX muestra_cedula ON muestra(cedula)");
                var planes = new ArrayList<Object>();
                try (var ps = db.prepareStatement("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) SELECT * FROM muestra WHERE cedula=?")) {
                    ps.setString(1,cedula);
                    for (int n=0; n<12; n++) {
                        try (var rs = ps.executeQuery()) {
                            assertTrue(rs.next());
                            var plan = JSON.readTree(rs.getString(1)).get(0);
                            assertEquals(1,plan.path("Plan").path("Actual Rows").asInt());
                            if (n > 0) planes.add(plan);
                        }
                    }
                }
                Files.writeString(DIR.resolve(modo + "-indice.json"), JSON.writerWithDefaultPrettyPrinter().writeValueAsString(planes));
            }
        }
    }
}
