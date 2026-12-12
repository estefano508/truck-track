package edu.org.trucktrack.usuario.repository;

/**
 * Indica que ya existe un usuario con el mismo username o correo.
 */
public class UsuarioDuplicadoException extends RuntimeException {

    public UsuarioDuplicadoException(String message, Throwable cause) {
        super(message, cause);
    }
}
