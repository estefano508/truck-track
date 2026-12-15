package edu.org.trucktrack.integracion;

import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.repository.ConductorExternoRepository;
import edu.org.trucktrack.integracion.service.ConductorExternoService;
import edu.org.trucktrack.integracion.service.ImportacionCsvService;

import jakarta.validation.Validation;

import org.apache.commons.csv.CSVFormat;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConductorExternoServiceTest {
    @Test
    void normalizaYValidaLosCamposDelAlta() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var repo = mock(ConductorExternoRepository.class);
            var servicio = new ConductorExternoService(repo, factory.getValidator());
            var valido = new ConductorExterno("ext-1", "PAB-1234", "Ana", "Pérez", "1710034065", "ana@example.org");
            var entrada = new ConductorExterno(" ext-1 ", "pab-1234", " Ana", " Pérez ", "1710034065", "ana@example.org");
            when(repo.insertar(valido)).thenReturn(1, 0);
            assertEquals(valido, servicio.registrar(entrada));
            assertThrows(IllegalArgumentException.class, () -> servicio.registrar(entrada));
            assertThrows(IllegalArgumentException.class, () -> servicio.validar(
                    new ConductorExterno("a", "PAB-1234", "Ana", "Pérez", "1710034066", "ana@example.org"), false));
            assertThrows(IllegalArgumentException.class, () -> servicio.validar(
                    new ConductorExterno("a", "PAB-1234", "Ana", "Pérez", "1710034065", "invalido"), false));
            assertThrows(IllegalArgumentException.class, () -> servicio.validar(
                    new ConductorExterno("a", "QQ-1234", "Ana", "Pérez", "1710034065", "ana@example.org"), false));
        }
    }

    @Test
    void separaElUltimoTerminoYConservaLaComaEntreComillas() throws Exception {
        String csv = "cedula,nombre_completo,correo\r\n1710034065,\"Ana María Pérez\",ana@example.org\r\n"
                + "1710034065,\"Ana, María Pérez\",ana@example.org\r\n1710034065,Ana,ana@example.org\r\n";
        try (var parser = CSVFormat.DEFAULT.builder().setHeader().get().parse(new java.io.StringReader(csv))) {
            var filas = parser.iterator();
            var primera = ImportacionCsvService.convertir(filas.next(), true);
            assertEquals("Ana María", primera.nombre());
            assertEquals("Pérez", primera.apellido());
            assertEquals("Ana, María", ImportacionCsvService.convertir(filas.next(), true).nombre());
            assertThrows(IllegalArgumentException.class, () -> ImportacionCsvService.convertir(filas.next(), true));
        }
    }
}
