package edu.org.trucktrack.usuario.repository;

/**
 * Indica un error al consultar los datos persistidos de usuarios.
 */
public class UsuarioAccesoDatosException extends RuntimeException {

    public UsuarioAccesoDatosException(String message, Throwable cause) {
        super(message, cause);
    }
}
