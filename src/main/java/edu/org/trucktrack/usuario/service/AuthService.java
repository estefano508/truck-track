
package edu.org.trucktrack.usuario.service;

import edu.org.trucktrack.validacion.service.CamposInvalidos;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.usuario.repository.UsuarioRepository;
import edu.org.trucktrack.usuario.dto.RegistroRequest;
import edu.org.trucktrack.validacion.service.ValidacionesEcuadorService;

import java.util.Optional;

/**
 * Capa de negocio: decide si unas credenciales son válidas.
 *
 * Conexión: AuthController la invoca; ella consulta a UsuarioRepository.
 * UsuarioServletConfig crea la instancia y le pasa el repositorio.
 *
 * SOLID:
 * S: solo contiene la regla de autenticación.
 * D: depende de la interfaz UsuarioRepository.
 */
public class AuthService {
    // BCrypt genera una sal distinta para cada registro.
    private final org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder claves =
            new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder(12);

    private final UsuarioRepository usuarioRepository;

    public AuthService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Autentica un usuario.
     * Busca el username y comprueba que la contraseña coincida.
     * Devuelve el usuario si las credenciales son correctas;
     * de lo contrario, devuelve un Optional vacío.
     */
    public Optional<Usuario> autenticar(
            String username, String password) {

        if (username == null || password == null) {
            throw new CredencialesInvalidasException(
                    "Usuario y clave son obligatorios");
        }

        Optional<Usuario> usuario = usuarioRepository.findByUsername(username.trim())
                .filter(u -> password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72 && claves.matches(password, u.getPassword()));

        if (usuario.isEmpty()) {
            throw new CredencialesInvalidasException(
                    "Credenciales incorrectas");
        }

        return usuario;
    }

    public Usuario registrar(RegistroRequest datos) {
        if (!ValidacionesEcuadorService.esCedulaEcuatoriana(datos.cedula())) {
            throw new CamposInvalidos("cedula",
                    "La cédula ecuatoriana ingresada no es válida");
        }

        if (datos.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new CamposInvalidos("password", "La clave supera los 72 bytes de BCrypt");
        }
        return usuarioRepository.save(new Usuario(
                datos.username().trim(),
                claves.encode(datos.password()),
                datos.nombreCompleto().trim(),
                "CONDUCTOR",
                datos.correo().trim().toLowerCase(),
                datos.cedula().trim()
        ));
    }
}
