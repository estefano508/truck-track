package edu.org.trucktrack.integracion.controller;

import edu.org.trucktrack.integracion.dto.Carga;
import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.service.CargaService;
import edu.org.trucktrack.integracion.service.ConductorExternoService;
import edu.org.trucktrack.integracion.service.EnsayosImportacion;
import edu.org.trucktrack.integracion.service.ImportacionCsvService;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.csv.CSVFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/integracion-conductores")
public class IntegracionConductoresController {
    private final ConductorExternoService directorio;
    private final EnsayosImportacion ensayos;
    private final CargaService cargas;

    IntegracionConductoresController(ConductorExternoService directorio, EnsayosImportacion ensayos, CargaService cargas) {
        this.cargas = cargas;
        this.directorio = directorio;
        this.ensayos = ensayos;
    }

    // Las consultas REST y el endpoint SOAP comparten reglas y repositorio.
    private ConductorExternoService.Filtros filtrosDe(Map<String,String> f) {
        return new ConductorExternoService.Filtros(f.getOrDefault("nombre", "").strip(),
                f.getOrDefault("apellido", "").strip(), f.getOrDefault("cedula", "").strip(),
                f.getOrDefault("placa", "").strip());
    }

    // El panel administrativo consulta los resultados sin reenviar el CSV.
    @GetMapping("/cargas")
    List<Carga> historial(@RequestParam(defaultValue="0") int pagina) {
        return cargas.historial(pagina);
    }

    @GetMapping("/cargas/{id}/errores")
    List<Carga.ErrorFila> errores(@PathVariable long id, @RequestParam(defaultValue="0") int pagina) {
        return cargas.errores(id, pagina);
    }

    @GetMapping
    ConductorExternoService.Pagina listar(@RequestParam Map<String, String> filtros,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "25") int limite) {
        return directorio.listar(filtrosDe(filtros), pagina, limite);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ConductorExterno registrar(@RequestBody ConductorExterno conductor) {
        return directorio.registrar(conductor);
    }

    @PostMapping(path = "/ensayos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    EnsayosImportacion.Ensayo importar(@RequestParam MultipartFile archivo,
            @RequestParam(defaultValue = "false") boolean prueba,
            @RequestParam(defaultValue = "true") boolean sinGuardar,
            @RequestParam(defaultValue = "false") boolean lotes) throws IOException {
        if (archivo.getSize() > ImportacionCsvService.MAX_BYTES) {
            throw new IllegalArgumentException("El CSV excede 24 MiB");
        }
        return ensayos.iniciar(archivo.getOriginalFilename(), archivo.getBytes(),
                new ImportacionCsvService.Opciones(prueba, sinGuardar, lotes));
    }

    @GetMapping("/ensayos")
    List<EnsayosImportacion.Ensayo> ensayos() { return ensayos.listar(); }

    @PostMapping("/ensayos/{id}/cancelar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancelar(@PathVariable UUID id) { ensayos.cancelar(id); }

    // Exporta por páginas para mantener acotado el conjunto de filas en memoria.
    @GetMapping("/csv")
    void exportar(@RequestParam Map<String, String> filtros, HttpServletResponse response) throws IOException {
        int limite = 1000;
        var pagina = directorio.listar(filtrosDe(filtros), 0, limite);
        long total = pagina.total();
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=conductores-externos.csv");
        var formato = CSVFormat.DEFAULT.builder().setHeader("id", "placa", "nombre", "apellido", "cedula", "correo").get();
        try (var csv = formato.print(response.getWriter())) {
            for (int numero = 0; ; numero++) {
                for (var c : pagina.conductores()) {
                    csv.printRecord(c.id(), c.placa(), celda(c.nombre()), celda(c.apellido()),
                            c.cedula(), celda(c.correo()));
                }
                if (pagina.conductores().size() < limite || (long) (numero + 1) * limite >= total) break;
                pagina = directorio.listar(filtrosDe(filtros), numero + 1, limite);
            }
        }
    }

    // Evita que una hoja de cálculo ejecute fórmulas contenidas en el CSV.
    private static String celda(String valor) {
        return !valor.isEmpty() && "=+-@".indexOf(valor.charAt(0)) >= 0 ? "'" + valor : valor;
    }

    @ExceptionHandler(edu.org.trucktrack.validacion.service.CamposInvalidos.class)
    ResponseEntity<?> campos(edu.org.trucktrack.validacion.service.CamposInvalidos error) {
        return ResponseEntity.badRequest().body(Map.of("error", error.getMessage(), "campos", error.campos()));
    }

    @ExceptionHandler(ConductorExternoService.Duplicado.class)
    ResponseEntity<?> duplicado(ConductorExternoService.Duplicado error) {
        return ResponseEntity.status(409).body(Map.of("error", error.getMessage(), "campos", error.campos()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> entradaInvalida(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(Map.of("error", error.getMessage()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> archivoGrande() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("error", "El CSV excede 24 MiB"));
    }
}
