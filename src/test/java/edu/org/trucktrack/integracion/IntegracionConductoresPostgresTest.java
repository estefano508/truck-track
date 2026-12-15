package edu.org.trucktrack.integracion;

import edu.org.trucktrack.accidente.config.WebServiceConfig;
import edu.org.trucktrack.integracion.config.ConductoresSoapConfig;
import edu.org.trucktrack.integracion.config.IntegracionAccesoConfig;
import edu.org.trucktrack.integracion.controller.IntegracionConductoresController;
import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.repository.JdbcCargaRepository;
import edu.org.trucktrack.integracion.repository.JdbcConductorExternoRepository;
import edu.org.trucktrack.integracion.service.CargaService;
import edu.org.trucktrack.integracion.service.ConductorExternoService;
import edu.org.trucktrack.integracion.service.EnsayosImportacion;
import edu.org.trucktrack.integracion.service.ImportacionCsvService;
import edu.org.trucktrack.integracion.soap.client.ConductoresSoapClient;
import edu.org.trucktrack.integracion.soap.endpoint.CargasSoapEndpoint;
import edu.org.trucktrack.integracion.soap.endpoint.ConductoresSoapEndpoint;
import edu.org.trucktrack.usuario.controller.JwtFiltro;
import edu.org.trucktrack.usuario.controller.JwtService;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.usuario.repository.UsuarioRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.w3c.dom.Element;

import static edu.org.trucktrack.integracion.soap.xml.XmlConductores.*;
import static org.junit.jupiter.api.Assertions.*;

import tools.jackson.databind.json.JsonMapper;

@EnabledIfSystemProperty(named = "trucktrack.soap.it", matches = "true")
@SpringBootTest(classes = IntegracionConductoresPostgresTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IntegracionConductoresPostgresTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({CargasSoapEndpoint.class, CargaService.class, JdbcCargaRepository.class, WebServiceConfig.class, ConductoresSoapConfig.class, ConductoresSoapEndpoint.class,
            ConductoresSoapClient.class, JdbcConductorExternoRepository.class, ConductorExternoService.class,
            ImportacionCsvService.class, EnsayosImportacion.class, IntegracionConductoresController.class,
            IntegracionAccesoConfig.class, JwtService.class, JwtFiltro.class})
    static class Config {}

    // Se verifica el filtro real sin depender de cuentas del esquema de producción.
    @MockitoBean UsuarioRepository usuarios;
    @Autowired JwtService jwt;

    @org.junit.jupiter.api.BeforeEach
    void prepararAdministrador() {
        org.mockito.Mockito.when(usuarios.findByUsername("prueba")).thenReturn(java.util.Optional.of(
                new Usuario("prueba", "", "Administrador de prueba", "ADMIN", "prueba@example.test")));
    }

    private HttpRequest.Builder autorizado(String ruta) {
        return rest(ruta).header("Authorization", "Bearer " + jwt.emitir("prueba"));
    }

    private static final String ESQUEMA = "soap_it_" + UUID.randomUUID().toString().replace("-", "");
    private static String url, usuario, password;
    private static boolean creado;

    @LocalServerPort int puerto;
    @Autowired ConductoresSoapClient cliente;
    @Autowired ImportacionCsvService servicio;

    // Crea un esquema de prueba propio e instala únicamente el DDL del módulo.
    @DynamicPropertySource
    static void baseAislada(DynamicPropertyRegistry registry) throws Exception {
        registry.add("trucktrack.soap.token", () -> ESQUEMA);
        registry.add("TRUCKTRACK_JWT_SECRET", () -> ESQUEMA);
        var props = new Properties();
        try (var entrada = IntegracionConductoresPostgresTest.class.getResourceAsStream("/application.properties")) {
            props.load(entrada);
        }
        url = System.getenv().getOrDefault("SPRING_DATASOURCE_URL", props.getProperty("spring.datasource.url"));
        usuario = System.getenv().getOrDefault("SPRING_DATASOURCE_USERNAME", props.getProperty("spring.datasource.username"));
        password = System.getenv().getOrDefault("SPRING_DATASOURCE_PASSWORD", props.getProperty("spring.datasource.password"));
        try (var con = DriverManager.getConnection(url, usuario, password); var stmt = con.createStatement()) {
            stmt.execute("CREATE SCHEMA " + ESQUEMA);
            creado = true;
        }
        registry.add("spring.datasource.url", () -> url + (url.contains("?") ? "&" : "?") + "currentSchema=" + ESQUEMA);
        registry.add("spring.datasource.username", () -> usuario);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.sql.init.schema-locations", () -> "classpath:conductores-integracion.sql");
    }

    @AfterAll
    static void limpiar() throws Exception {
        if (!creado) return;
        try (var con = DriverManager.getConnection(url, usuario, password); var stmt = con.createStatement()) {
            stmt.execute("DROP SCHEMA " + ESQUEMA + " CASCADE");
        }
    }

    // Solo se activa bajo petición expresa y trabaja en el esquema aleatorio de esta prueba.
    @Test
    @EnabledIfSystemProperty(named="trucktrack.saturacion", matches="true")
    void medirDesdeSimulador(@Autowired javax.sql.DataSource fuente) throws Exception {
        try (var conexion = DriverManager.getConnection(url, usuario, password)) {
            conexion.setSchema(ESQUEMA);
            assertEquals(ESQUEMA, conexion.getSchema());
            new MedicionSimulador(conexion, fuente.unwrap(com.zaxxer.hikari.HikariDataSource.class), puerto, ESQUEMA).ejecutar();
        }
    }

    @Test
    void publicaContratoYProcesaOperacionesPorHttp() throws Exception {
        var wsdl = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + puerto + "/ws/conductores.wsdl")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, wsdl.statusCode());
        assertTrue(wsdl.body().contains("enviarLote"));
        assertTrue(wsdl.body().contains("consultarCarga"));
        java.nio.file.Files.writeString(java.nio.file.Path.of("target/conductores.wsdl"), wsdl.body());
        var xsd = HttpClient.newHttpClient().send(rest("/ws/conductoresSchema.xsd").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, xsd.statusCode());
        assertTrue(xsd.body().contains("base64Binary"));
        for (String operacion : new String[]{"registrarConductor", "listarConductores", "contarConductores",
                "buscarConductorPorCedula", "buscarConductorPorPlaca", "importarConductoresCSV"}) {
            assertTrue(wsdl.body().contains("name=\"" + operacion + "\""), operacion);
        }

        var ana = new ConductorExterno("id-1", "PAA-0000", "Ana", "Pérez", "1710034065", "ana@example.org");
        assertEquals(ana, cliente.registrar(ana));
        assertThrows(IllegalArgumentException.class, () -> cliente.registrar(ana));
        assertEquals(1, cliente.listar(Map.of("apellido", "Pér"), 0, 25).total());
        assertEquals(0, cliente.listar(Map.of(), 1, 25).conductores().size());
        for (String campo : new String[]{"cedula", "placa"}) {
            String nombre = campo.equals("cedula") ? "buscarConductorPorCedula" : "buscarConductorPorPlaca";
            var request = raiz(NS, nombre + "Request");
            agregar(request, campo, campo.equals("cedula") ? ana.cedula() : ana.placa());
            var respuesta = cliente.enviar(nombre, request);
            assertNull(respuesta.error());
            assertEquals(ana, leer(hijo(respuesta.respuesta(), NS, "conductor")));
        }

        String csv = "cedula,nombre_completo,correo\n1710034065,Ana Pérez,ana@example.org\n"
                + "1710034073,María José Gómez,maria@example.org\n1710034074,Entrada Inválida,x@example.org\n";
        assertResultado(importar(csv, true, false), "1", "1", "1");
        assertEquals("1", contar());
        assertResultado(importar(csv, false, true), "1", "1", "1");
        assertEquals("2", contar());
        assertResultado(importar(csv, false, true), "0", "2", "1");
        assertNotNull(importar("cabecera,invalida\n1,2", false, false).error());
        var base64Invalido = raiz(NS, "importarConductoresCSVRequest");
        agregar(base64Invalido, "csv", "###");
        assertNotNull(cliente.enviar("importarConductoresCSV", base64Invalido).error());
        assertEquals("2", contar());

        UUID ejecucion = UUID.randomUUID();
        servicio.reservar(ejecucion);
        try {
            servicio.cancelar(ejecucion);
            Element request = solicitudCsv(csv, false, false);
            agregar(request, "ejecucion", ejecucion);
            assertEquals("Importación cancelada", cliente.enviar("importarConductoresCSV", request).error());
            assertEquals("2", contar());
        } finally {
            servicio.liberar(ejecucion);
        }
        Element vencida = solicitudCsv(csv, false, false);
        agregar(vencida, "ejecucion", ejecucion);
        assertEquals("La ejecución del intermediario ya terminó",
                cliente.enviar("importarConductoresCSV", vencida).error());
        assertEquals("2", contar());
        probarLotes(ana);
        if (Boolean.getBoolean("trucktrack.lotes.it")) probarArchivoMixto();
    }

    // Comprueba la cadena HTTP, SOAP, transacción, historial REST y detalle por línea.
    private void probarLotes(ConductorExterno repetida) throws Exception {
        var http = HttpClient.newHttpClient();
        // La misma colisión se entrega en REST con el código y los campos que necesita el formulario.
        var duplicada = autorizado("/api/v1/integracion-conductores").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(new JsonMapper().writeValueAsString(repetida))).build();
        var conflicto = http.send(duplicada, HttpResponse.BodyHandlers.ofString());
        assertEquals(409, conflicto.statusCode());
        assertEquals(3, new JsonMapper().readTree(conflicto.body()).path("campos").size());
        var contrato = http.send(rest("/ws/conductores?wsdl").GET().build(), HttpResponse.BodyHandlers.ofString());
        assertTrue(contrato.body().contains("enviarLote"), contrato.body());
        Element consulta = raiz(NS, "consultarCargaRequest");
        agregar(consulta, "credencial", "incorrecta");
        agregar(consulta, "cargaId", 1);
        assertNotNull(cliente.enviar("consultarCarga", consulta).error());

        Element inicial = lote(0, 2);
        assertNotNull(cliente.enviar("enviarLote", inicial).error());
        escribir(inicial, repetida);
        escribir(inicial, new ConductorExterno("x", "GAA-1234", "Eva", "Luz", "123", "eva@example.test"));
        var envio = cliente.enviar("enviarLote", inicial);
        assertNull(envio.error(), envio.error());
        var r = envio.respuesta();
        assertEquals("EN_PROCESO", texto(r,"estado"));
        assertEquals("1", texto(r,"duplicadas"));
        assertEquals("1", texto(r,"rechazadas"));
        assertEquals("2", texto(hijo(r,NS,"error"),"linea"));
        long id = Long.parseLong(texto(r,"cargaId"));

        var fin = lote(id, 4);
        escribir(fin, new ConductorExterno("z", "GAA-1234", "Eva", "Luz", "1710034107", "eva@example.test"));
        var ultimo = cliente.enviar("enviarLote", fin);
        assertNull(ultimo.error(), ultimo.error());
        assertNotNull(cliente.enviar("enviarLote", fin).error());
        hijo(consulta,NS,"credencial").setTextContent(ESQUEMA);
        hijo(consulta,NS,"cargaId").setTextContent(Long.toString(id));
        var resumen = cliente.enviar("consultarCarga", consulta).respuesta();
        assertEquals("COMPLETADA", texto(resumen,"estado"));
        assertEquals("1", texto(resumen,"insertadas"));
        var historial = http.send(autorizado("/api/v1/integracion-conductores/cargas").GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, historial.statusCode());
        assertTrue(historial.body().contains("ensayo.csv"));
        var detalle = http.send(autorizado("/api/v1/integracion-conductores/cargas/" + id + "/errores")
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, detalle.statusCode());
        assertEquals(2, new JsonMapper().readTree(detalle.body()).size());
    }

    // Ensayo opcional del archivo de entrega. El esquema completo se retira en AfterAll.
    private void probarArchivoMixto() throws Exception {
        var ruta = java.nio.file.Path.of("datos/conductores_50000.csv");
        long carga = 0;
        int enviadas = 0;
        int incidencias = 0;
        try (var lector = java.nio.file.Files.newBufferedReader(ruta)) {
            lector.readLine();
            for (int n=0; n<50; n++) {
                var bloque = lote(carga, enviadas+2);
                hijo(bloque, NS, "archivo").setTextContent(ruta.getFileName().toString());
                hijo(bloque, NS, "total").setTextContent("50000");
                for (int j=0; j<1000; j++) {
                    String[] c = lector.readLine().split(",", -1);
                    escribir(bloque, new ConductorExterno(c[0],c[1],c[2],c[3],c[4],c[5]));
                }
                var envio = cliente.enviar("enviarLote", bloque);
                assertNull(envio.error(), envio.error());
                var r = envio.respuesta();
                carga = Long.parseLong(texto(r,"cargaId"));
                enviadas += 1000;
                incidencias += r.getElementsByTagNameNS(NS,"error").getLength();
                if (n==49) {
                    System.out.println("LOTE MIXTO " + texto(r,"insertadas") + " / " + texto(r,"duplicadas") + " / " + texto(r,"rechazadas"));
                    assertEquals("COMPLETADA", texto(r,"estado"));
                    assertEquals("49000", texto(r,"insertadas"));
                    assertEquals("250", texto(r,"duplicadas"));
                    assertEquals("750", texto(r,"rechazadas"));
                    assertEquals(1000, incidencias);
                }
            }
        }
    }

    private Element lote(long id, int linea) {
        var lote = raiz(NS,"enviarLoteRequest");
        agregar(lote,"credencial", ESQUEMA);
        agregar(lote,"cargaId", id);
        agregar(lote,"archivo", "ensayo.csv");
        agregar(lote,"total", 3);
        agregar(lote,"primeraLinea", linea);
        return lote;
    }

    @Test
    @EnabledIfSystemProperty(named = "trucktrack.soap.carga", matches = "true")
    void comparaLineaBaseYLotesConReversion() {
        int[] tamanos = java.util.Arrays.stream(System.getProperty("trucktrack.soap.tamanos", "10000,50000,100000").split(","))
                .map(String::strip).mapToInt(Integer::parseInt).toArray();
        for (boolean lotes : new boolean[]{false, true}) {
            for (int filas : tamanos) {
                assertTrue(filas > 0 && filas <= ImportacionCsvService.MAX_FILAS);
                String csv = csvCarga(filas);
                var envio = importar(csv, true, lotes);
                if (envio.timeout() || ImportacionCsvService.TIEMPO_AGOTADO.equals(envio.error())) {
                    System.out.printf("CARGA filas=%d lotes=%s csv=%d solicitud=%d respuesta=%d http=%d timeout=%s%n",
                            filas, lotes, csv.getBytes(StandardCharsets.UTF_8).length, envio.solicitudBytes(),
                            envio.respuestaBytes(), envio.httpMs(), envio.error());
                    continue;
                }
                assertNull(envio.error(), "ensayo " + filas + " filas; lotes=" + lotes);
                Element m = envio.respuesta();
                assertEquals(String.valueOf(filas), texto(m, "recibidos"));
                assertEquals(String.valueOf(filas), texto(m, "registrados"));
                System.out.printf("CARGA filas=%d lotes=%s csv=%s solicitud=%d respuesta=%d http=%d "
                                + "lectura=%s insercion=%s servidor=%s heap=%s cpu=%s%n",
                        filas, lotes, texto(m, "csvBytes"), envio.solicitudBytes(), envio.respuestaBytes(),
                        envio.httpMs(), texto(m, "lecturaMs"), texto(m, "insercionMs"),
                        texto(m, "totalServidorMs"), texto(m, "heapMaxBytes"), texto(m, "cpuHiloMs"));
            }
        }
    }

    private static String csvCarga(int filas) {
        var csv = new StringBuilder("id,placa,nombre,apellido,cedula,correo\n");
        for (int i = 0; i < filas; i++) {
            String base = "18" + String.format(java.util.Locale.ROOT, "%07d", i);
            int suma = 0;
            for (int n = 0; n < 9; n++) {
                int valor = (base.charAt(n) - '0') * (n % 2 == 0 ? 2 : 1);
                suma += valor > 9 ? valor - 9 : valor;
            }
            csv.append("CARGA-").append(i).append(",A").append((char) ('A' + i / 260_000))
                    .append((char) ('A' + i / 10_000 % 26)).append('-');
            csv.append(String.format(java.util.Locale.ROOT, "%04d", i % 10_000))
                    .append(",Prueba,Apellido,").append(base).append((10 - suma % 10) % 10)
                    .append(",carga").append(i).append("@example.test\n");
        }
        return csv.toString();
    }

    private String contar() {
        var salida = cliente.enviar("contarConductores", raiz(NS, "contarConductoresRequest"));
        assertNull(salida.error());
        return texto(salida.respuesta(), "total");
    }

    @Test
    void intermediarioRequiereJWTYExponeCargaYExportacion() throws Exception {
        HttpClient http = HttpClient.newHttpClient();
        var directorio = rest("/api/v1/integracion-conductores").GET().build();
        assertEquals(401, http.send(directorio, HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(200, http.send(autorizado("/api/v1/integracion-conductores").GET().build(),
                HttpResponse.BodyHandlers.discarding()).statusCode());

        // Carga un CSV con reversión a través de la misma ruta multipart que usa React.
        String cuerpo = "--fixture\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\"prueba.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\nid,placa,nombre,apellido,cedula,correo\n"
                + "fixture-1,GZZ-8888,María,Ávila,1710034099,maria@example.test\n"
                + "fila,incompleta\n\r\n--fixture--\r\n";
        var cargar = autorizado("/api/v1/integracion-conductores/ensayos")
                .header("Content-Type", "multipart/form-data; boundary=fixture")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build();
        var inicio = http.send(cargar, HttpResponse.BodyHandlers.ofString());
        assertEquals(202, inicio.statusCode(), inicio.body());
        var json = JsonMapper.builder().build();
        String id = json.readTree(inicio.body()).get("id").asText();
        var lista = autorizado("/api/v1/integracion-conductores/ensayos").GET().build();
        boolean completo = false;
        long limite = System.nanoTime() + java.time.Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < limite && !completo) {
            var respuesta = http.send(lista, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, respuesta.statusCode());
            var ensayo = json.readTree(respuesta.body()).get(0);
            assertEquals(id, ensayo.get("id").asText());
            if ("En curso".equals(ensayo.get("estado").asText())) {
                Thread.sleep(50);
                continue;
            }
            assertEquals("Completada", ensayo.get("estado").asText(), respuesta.body());
            assertEquals(1, ensayo.get("resultado").get("registrados").asInt());
            var progreso = ensayo.get("progreso");
            assertEquals(2, progreso.get("recibidos").asInt());
            assertEquals(1, progreso.get("registrados").asInt());
            assertEquals(1, progreso.get("rechazados").asInt());
            assertEquals(1, progreso.get("motivos").get("Número de columnas inválido").asInt());
            assertTrue(progreso.get("ramPorcentaje").asDouble() > 0);
            assertTrue(progreso.get("ramPorcentaje").asDouble() <= 100);
            assertTrue(ensayo.get("solicitudBytes").asLong() > ensayo.get("csvBytes").asLong());
            completo = true;
        }
        assertTrue(completo, "El ensayo REST debe finalizar");

        var exportar = autorizado("/api/v1/integracion-conductores/csv?cedula=1710034099").GET().build();
        var csv = http.send(exportar, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, csv.statusCode());
        assertEquals("id,placa,nombre,apellido,cedula,correo", csv.body().strip());
    }

    private HttpRequest.Builder rest(String ruta) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta));
    }

    private ConductoresSoapClient.Intercambio importar(String csv, boolean revertir, boolean lotes) {
        return cliente.enviar("importarConductoresCSV", solicitudCsv(csv, revertir, lotes));
    }

    private static Element solicitudCsv(String csv, boolean revertir, boolean lotes) {
        Element request = raiz(NS, "importarConductoresCSVRequest");
        agregar(request, "csv", Base64.getEncoder().encodeToString(csv.getBytes(StandardCharsets.UTF_8)));
        agregar(request, "prueba", true);
        agregar(request, "sinGuardar", revertir);
        agregar(request, "lotes", lotes);
        return request;
    }

    private static void assertResultado(ConductoresSoapClient.Intercambio respuesta,
                                       String registrados, String duplicados, String rechazados) {
        assertNull(respuesta.error());
        assertEquals("3", texto(respuesta.respuesta(), "recibidos"));
        assertEquals(registrados, texto(respuesta.respuesta(), "registrados"));
        assertEquals(duplicados, texto(respuesta.respuesta(), "duplicados"));
        assertEquals(rechazados, texto(respuesta.respuesta(), "rechazados"));
    }
}
