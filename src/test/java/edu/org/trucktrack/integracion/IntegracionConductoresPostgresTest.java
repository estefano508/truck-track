package edu.org.trucktrack.integracion;

import static edu.org.trucktrack.integracion.XmlConductores.*;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.CookieManager;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import edu.org.trucktrack.accidente.config.WebServiceConfig;
import edu.org.trucktrack.usuario.controller.AuthController;
import edu.org.trucktrack.usuario.model.Usuario;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Element;
import tools.jackson.databind.json.JsonMapper;

@EnabledIfSystemProperty(named = "trucktrack.soap.it", matches = "true")
@SpringBootTest(classes = IntegracionConductoresPostgresTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class IntegracionConductoresPostgresTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import({WebServiceConfig.class, ConductoresSoapConfig.class, ConductoresSoapEndpoint.class,
            ConductoresSoapClient.class, ConductorExternoRepository.class, ConductorExternoService.class,
            ImportacionCsvService.class, EnsayosImportacion.class, IntegracionConductoresController.class,
            IntegracionAccesoConfig.class, SesionPrueba.class})
    static class Config {}

    @RestController
    static class SesionPrueba {
        @PostMapping("/fixture/sesion")
        void iniciar(HttpSession sesion) {
            sesion.setAttribute(AuthController.USUARIO_SESION,
                    new Usuario("prueba", "", "Administrador de prueba", "ADMIN", "prueba@example.test"));
        }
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

    @Test
    void publicaContratoYProcesaLasSeisOperacionesPorHttp() throws Exception {
        var wsdl = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + puerto + "/ws/conductores.wsdl")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, wsdl.statusCode());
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
    void intermediarioRequiereSesionYExponeCargaYExportacion() throws Exception {
        HttpClient http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var directorio = rest("/api/v1/integracion-conductores").GET().build();
        assertEquals(401, http.send(directorio, HttpResponse.BodyHandlers.discarding()).statusCode());
        var login = rest("/fixture/sesion").POST(HttpRequest.BodyPublishers.noBody()).build();
        assertEquals(200, http.send(login, HttpResponse.BodyHandlers.discarding()).statusCode());
        assertEquals(200, http.send(directorio, HttpResponse.BodyHandlers.discarding()).statusCode());

        // Carga un CSV con reversión a través de la misma ruta multipart que usa React.
        String cuerpo = "--fixture\r\nContent-Disposition: form-data; name=\"archivo\"; filename=\"prueba.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\nid,placa,nombre,apellido,cedula,correo\n"
                + "fixture-1,GZZ-8888,María,Ávila,1710034099,maria@example.test\n"
                + "fila,incompleta\n\r\n--fixture--\r\n";
        var cargar = rest("/api/v1/integracion-conductores/ensayos")
                .header("Content-Type", "multipart/form-data; boundary=fixture")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build();
        var inicio = http.send(cargar, HttpResponse.BodyHandlers.ofString());
        assertEquals(202, inicio.statusCode(), inicio.body());
        var json = JsonMapper.builder().build();
        String id = json.readTree(inicio.body()).get("id").asText();
        var lista = rest("/api/v1/integracion-conductores/ensayos").GET().build();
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

        var exportar = rest("/api/v1/integracion-conductores/csv?cedula=1710034099").GET().build();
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
