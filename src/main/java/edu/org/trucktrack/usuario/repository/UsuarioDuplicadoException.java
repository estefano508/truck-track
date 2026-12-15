package edu.org.trucktrack.usuario.repository;

/**
 * Indica que ya existe un usuario con el mismo username o correo.
 */
public class UsuarioDuplicadoException extends RuntimeException {

    private final java.util.Map<String, String> campos;
    public java.util.Map<String, String> campos() { return campos; }

    public UsuarioDuplicadoException(String campo, String mensaje, Throwable causa) {
        super(mensaje, causa);
        campos = java.util.Map.of(campo, mensaje);
    }

    public UsuarioDuplicadoException(String message, Throwable cause) {
        super(message, cause);
        campos = java.util.Map.of();
    }
}
