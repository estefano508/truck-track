
package edu.org.trucktrack.usuario.model;

/**
 * Modelo de dominio: representa un usuario del sistema
 * de administración de la flota de taxis.
 *
 * Contiene las credenciales, nombre completo y rol.
 *
 * SOLID (S): su única responsabilidad es almacenar
 * la información del usuario.
 */
public class Usuario {

    private final String username;
    private final String password;
    private final String nombreCompleto;
    private final String rol;
    private final String correo;
    private final String cedula;

    /**
     * Constructor para crear un usuario completo.
     */
    public Usuario(String username, String password,
                   String nombreCompleto, String rol, String correo,
                   String cedula) {

        this.username = username;
        this.password = password;
        this.nombreCompleto = nombreCompleto;
        this.rol = rol;
        this.correo = correo;
        this.cedula = cedula;
    }

    public Usuario(String username, String password,
                   String nombreCompleto, String rol, String correo) {
        this(username, password, nombreCompleto, rol, correo, null);
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getNombreCompleto() {
        return nombreCompleto;
    }

    public String getRol() {
        return rol;
    }

    public String getCorreo() {
        return correo;
    }

    public String getCedula() {
        return cedula;
    }
}
