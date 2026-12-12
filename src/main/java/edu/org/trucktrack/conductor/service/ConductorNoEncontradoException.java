
package edu.org.trucktrack.conductor.service;

/**
 * Error de negocio: se solicitó un conductor
 * mediante su ID, pero no existe en el sistema.
 */
public class ConductorNoEncontradoException extends RuntimeException {

    public ConductorNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
