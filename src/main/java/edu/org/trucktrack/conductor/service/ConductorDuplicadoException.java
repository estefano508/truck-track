
package edu.org.trucktrack.conductor.service;

/**
 * Error de negocio: se intentó registrar
 * un taxi con una placa que ya existe.
 */
public class ConductorDuplicadoException extends RuntimeException {

    public ConductorDuplicadoException(String mensaje) {
        super(mensaje);
    }
}
