package edu.org.trucktrack.validacion.service;

import java.util.Map;

/**
 * Validaciones de documentos y placas usadas en Ecuador.
 */
public final class ValidacionesEcuadorService {

    private static final Map<Character, String> PROVINCIAS = Map.ofEntries(
            Map.entry('A', "Azuay"),
            Map.entry('B', "Bolívar"),
            Map.entry('U', "Cañar"),
            Map.entry('C', "Carchi"),
            Map.entry('D', "Zamora Chinchipe"),
            Map.entry('H', "Chimborazo"),
            Map.entry('X', "Cotopaxi"),
            Map.entry('O', "El Oro"),
            Map.entry('E', "Esmeraldas"),
            Map.entry('W', "Galápagos"),
            Map.entry('G', "Guayas"),
            Map.entry('I', "Imbabura"),
            Map.entry('L', "Loja"),
            Map.entry('R', "Los Ríos"),
            Map.entry('M', "Manabí"),
            Map.entry('V', "Morona Santiago"),
            Map.entry('N', "Napo"),
            Map.entry('Q', "Orellana"),
            Map.entry('S', "Pastaza"),
            Map.entry('P', "Pichincha"),
            Map.entry('Y', "Santa Elena"),
            Map.entry('Z', "Santo Domingo de los Tsáchilas"),
            Map.entry('K', "Sucumbíos"),
            Map.entry('T', "Tungurahua")
    );

    private ValidacionesEcuadorService() {
    }

    public static String obtenerProvinciaPlaca(String placa) {
        if (placa == null || placa.isBlank()) {
            return null;
        }
        return PROVINCIAS.get(Character.toUpperCase(placa.charAt(0)));
    }

    public static boolean esPlacaEcuatoriana(String placa) {
        return placa != null
                && placa.matches("^[A-Z]{3}-\\d{3,4}$")
                && obtenerProvinciaPlaca(placa) != null;
    }

    public static boolean esCedulaEcuatoriana(String cedula) {
        if (cedula == null || !cedula.matches("\\d{10}")) {
            return false;
        }

        int region = Integer.parseInt(cedula.substring(0, 2));
        if (region < 1 || region > 24 || cedula.charAt(2) > '5') {
            return false;
        }

        // Aplica los pesos alternos del módulo 10 a los primeros nueve dígitos.
        int suma = 0;
        for (int indice = 0; indice < 9; indice++) {
            int digito = Character.digit(cedula.charAt(indice), 10);
            if (indice % 2 == 0) {
                digito *= 2;
                suma += digito > 9 ? digito - 9 : digito;
            } else {
                suma += digito;
            }
        }

        int digitoVerificador = (10 - suma % 10) % 10;
        return digitoVerificador == Character.digit(cedula.charAt(9), 10);
    }
}
