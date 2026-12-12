package edu.org.trucktrack.validacion.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidacionesEcuadorServiceTest {

    @Test
    void obtieneProvinciaDesdeLaPrimeraLetraDeLaPlaca() {
        assertEquals("Pichincha",
                ValidacionesEcuadorService.obtenerProvinciaPlaca("PBA-1234"));
        assertEquals("Guayas",
                ValidacionesEcuadorService.obtenerProvinciaPlaca("gba-1234"));
        assertEquals("Zamora Chinchipe",
                ValidacionesEcuadorService.obtenerProvinciaPlaca("DBA-1234"));
        assertNull(ValidacionesEcuadorService.obtenerProvinciaPlaca("JBA-1234"));
    }

    @Test
    void validaFormatoYProvinciaDePlaca() {
        assertTrue(ValidacionesEcuadorService.esPlacaEcuatoriana("PBA-1234"));
        assertFalse(ValidacionesEcuadorService.esPlacaEcuatoriana("JBA-1234"));
        assertFalse(ValidacionesEcuadorService.esPlacaEcuatoriana("PBA1234"));
    }

    @Test
    void validaCedulaConElDigitoVerificadorEcuatoriano() {
        assertTrue(ValidacionesEcuadorService.esCedulaEcuatoriana("0931811087"));
        assertFalse(ValidacionesEcuadorService.esCedulaEcuatoriana("0931811088"));
        assertFalse(ValidacionesEcuadorService.esCedulaEcuatoriana("2531811087"));
        assertFalse(ValidacionesEcuadorService.esCedulaEcuatoriana("123"));
    }
}
