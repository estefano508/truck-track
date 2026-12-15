package edu.org.trucktrack.viaje;

import edu.org.trucktrack.conductor.repository.JdbcConductorRepository;
import edu.org.trucktrack.viaje.dto.*;
import edu.org.trucktrack.viaje.repository.JdbcViajeRepository;
import edu.org.trucktrack.viaje.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named="trucktrack.viaje.it", matches="true")
class ViajePostgresTest {
    @Test
    void crudYReversion() throws Exception {
        var props = new Properties();
        try (var in = Files.newInputStream(Path.of("src/main/resources/application.properties"))) {
            props.load(in);
        }
        String url = System.getenv().getOrDefault("SPRING_DATASOURCE_URL", props.getProperty("spring.datasource.url"));
        String user = System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", props.getProperty("spring.datasource.username"));
        String clave = System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", props.getProperty("spring.datasource.password"));
        String esquema = "viajes_it_" + UUID.randomUUID().toString().replace("-", "");
        var base = new JdbcTemplate(new DriverManagerDataSource(url, user, clave));
        // El DDL completo y sus semillas quedan aislados y se revierten al terminar.
        try (var conexion = java.sql.DriverManager.getConnection(url, user, clave);
             var sql = conexion.createStatement()) {
            conexion.setAutoCommit(false);
            try {
                sql.execute("CREATE SCHEMA " + esquema);
                sql.execute("SET LOCAL search_path TO " + esquema + ", public");
                String demo = Files.readString(Path.of("bd.sql"));
                sql.execute(demo.substring(demo.indexOf("BEGIN;") + 6, demo.lastIndexOf("COMMIT;")));
                // Simular una instalación anterior y ejecutar dos veces la actualización sin tocar public.
                String parche = Files.readString(Path.of("scripts/validaciones-existentes.sql"));
                parche = parche.substring(parche.indexOf("DO $$"), parche.lastIndexOf("COMMIT;"));
                for (String nombre : List.of("conductores", "usuarios", "viajes", "conductores_externos")) {
                    sql.execute("ALTER TABLE " + esquema + "." + nombre + " DROP CONSTRAINT validar_" + nombre);
                }
                sql.execute(parche);
                sql.execute(parche);
                for (String tabla : List.of("usuarios","conductores","viajes","cargas_combustible","alertas_ruta",
                        "alertas_ecu911_simuladas","accidentes_viales","conductores_externos","cargas_importacion",
                        "detalle_carga_importacion")) {
                    try (var rs = sql.executeQuery("SELECT count(*) FROM " + esquema + "." + tabla)) {
                        rs.next();
                        assertEquals(5, rs.getInt(1), tabla);
                    }
                }
            } finally {
                conexion.rollback();
            }
        }
        base.execute("CREATE SCHEMA " + esquema);
        try {
            var ds = new DriverManagerDataSource(url + (url.contains("?") ? "&" : "?") + "currentSchema=" + esquema, user, clave);
            var db = new JdbcTemplate(ds);
            assertEquals(esquema, db.queryForObject("SELECT current_schema()", String.class));
            // Solo se crean las tablas de operaciones. No se modifica PostGIS ni el esquema habitual.
            String ddl = Files.readString(Path.of("src/main/resources/schema.sql"));
            db.execute(ddl.substring(0, ddl.indexOf("CREATE EXTENSION")));
            db.execute(ddl.substring(ddl.indexOf("CREATE UNIQUE INDEX IF NOT EXISTS viaje_activo_unico")));
            db.execute("INSERT INTO usuarios(username,password_hash,nombre_completo,rol) VALUES ('ana','test','Ana','CONDUCTOR')");
            db.execute("INSERT INTO conductores(placa,conductor,ruta) SELECT 'PAB-'||i,'Ana','Quito' FROM generate_series(1000,1020) i");
            // SQL directo comprueba que la última barrera también funciona sin el servlet.
            assertThrows(org.springframework.dao.DataIntegrityViolationException.class, () ->
                    db.update("INSERT INTO conductores(placa,conductor,ruta) VALUES ('invalida','Ana','Quito')"));
            var pagina = new JdbcConductorRepository(ds).listar("", "qui", "activo", 1, 20);
            assertEquals(21, pagina.total());
            assertEquals(1, pagina.filas().size());

            var servicio = new ViajeService(new JdbcViajeRepository(ds));
            String foto = "data:image/png;base64,AAAA";
            var salida = new ViajeRequest("Quito", "Ibarra", 100, 10, 20, foto, "Cajas", "Luis", "0991234567");
            assertThrows(edu.org.trucktrack.validacion.service.CamposInvalidos.class, () ->
                    servicio.crear(new ViajeRequest("Quito", "Ibarra", 100, 10, 20, foto, "Cajas", "Luis", "123"), "ana", "Ana"));
            long id = servicio.crear(salida, "ana", "Ana").id();
            assertEquals(409, assertThrows(ReglaViaje.class, () -> servicio.crear(salida, "ana", "Ana")).estado);
            assertEquals(403, assertThrows(ReglaViaje.class, () -> servicio.cargas(id, "otro", false)).estado);
            assertEquals("Sacos", servicio.editar(id, new EntregaRequest("Sacos","Luis","0991234567"),"ana").cargaDescripcion());
            var carga = servicio.combustible(id, null, new CombustibleRequest(3, 4, foto), "ana");
            assertTrue(servicio.combustible(id, carga.id(), new CombustibleRequest(4, 5, null), "ana").conFactura());
            assertEquals(5, servicio.obtenerPropio(id, "ana", false).gastoCombustible());
            assertEquals(409, assertThrows(ReglaViaje.class, () -> servicio.eliminar(id,"ana")).estado);
            servicio.eliminarCarga(id, carga.id(), "ana");
            assertTrue(servicio.cargas(id, "ana", false).isEmpty());
            servicio.eliminar(id, "ana");
            assertTrue(servicio.listar("ana", false).isEmpty());

            // El UPDATE tiene éxito pero el INSERT posterior falla. El viaje debe seguir abierto.
            long segundo = servicio.crear(salida, "ana", "Ana").id();
            var cierre = new FinalizarViajeRequest(120, foto);
            db.execute("ALTER TABLE alertas_ruta ADD CONSTRAINT simular_fallo CHECK (mensaje <> 'Recorrido completado')");
            assertEquals(409, assertThrows(ReglaViaje.class, () -> servicio.finalizar(segundo, cierre,"ana",false)).estado);
            assertEquals("EN_CURSO", servicio.obtenerPropio(segundo, "ana",false).estado());
            assertNull(servicio.obtenerPropio(segundo, "ana",false).kilometrajeFinal());
            db.execute("ALTER TABLE alertas_ruta DROP CONSTRAINT simular_fallo");
            assertEquals("COMPLETADO", servicio.finalizar(segundo,cierre,"ana",false).estado());
            assertEquals(2, servicio.notificaciones("ana", false).size());
            assertEquals(409, assertThrows(ReglaViaje.class, () -> servicio.eliminar(segundo,"ana")).estado);
        } finally {
            base.execute("DROP SCHEMA " + esquema + " CASCADE");
        }
    }
}
