package edu.org.trucktrack.conductor.repository;

/**
 * Error técnico: falló la comunicación con la base de datos.
 * Envuelve una excepción SQL para no trasladar
 * detalles técnicos a las capas superiores.
 */
public class AccesoDatosException extends RuntimeException {

    public AccesoDatosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
