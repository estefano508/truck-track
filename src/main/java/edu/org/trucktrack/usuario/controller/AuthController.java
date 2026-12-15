package edu.org.trucktrack.usuario.controller;

import edu.org.trucktrack.usuario.dto.LoginRequest;
import edu.org.trucktrack.usuario.dto.RegistroRequest;
import edu.org.trucktrack.usuario.dto.UsuarioResponse;
import edu.org.trucktrack.usuario.mapper.UsuarioMapper;
import edu.org.trucktrack.usuario.model.Usuario;
import edu.org.trucktrack.usuario.service.AuthService;
import edu.org.trucktrack.usuario.service.CredencialesInvalidasException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Capa de presentación (HTTP).
 * Recibe las solicitudes de autenticación y responde al cliente.
 *
 * Flujo:
 * Cliente -> AuthController -> AuthService -> UsuarioRepository.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    // Nombre del atributo de sesión.
    public static final String USUARIO_SESION = "usuario";

    private final AuthService authService;

    public record LoginRespuesta(String username, String nombre, String rol, String correo, String token) {}
    private final JwtService jwt;

    public AuthController(AuthService authService, JwtService jwt) {
        this.jwt = jwt;
        this.authService = authService;
    }

    /**
     * POST /api/v1/auth/login
     * Verifica las credenciales del usuario.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginRespuesta> login(
            @Valid @RequestBody LoginRequest datos,
            HttpServletRequest request) {

        Usuario usuario = authService.autenticar(
                datos.username(),
                datos.password()
        ).orElseThrow(() -> new CredencialesInvalidasException(
                "Credenciales incorrectas"));

        // Se conserva el perfil en la respuesta para las pantallas existentes.
        var perfil = UsuarioMapper.desdeModelo(usuario);
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(new LoginRespuesta(perfil.username(), perfil.nombre(), perfil.rol(),
                        perfil.correo(), jwt.emitir(perfil.username())));
    }

    /**
     * POST /api/v1/auth/register
     * Crea una cuenta nueva con rol de vendedor.
     */
    @PostMapping("/register")
    public ResponseEntity<UsuarioResponse> registrar(
            @Valid @RequestBody RegistroRequest datos) {

        Usuario usuario = authService.registrar(datos);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UsuarioMapper.desdeModelo(usuario));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioResponse> usuarioActual(
            HttpServletRequest request) {

        Usuario usuario = (Usuario) request.getAttribute(USUARIO_SESION);

        if (usuario == null) {
            throw new CredencialesInvalidasException(
                    "No hay una sesión activa");
        }

        return ResponseEntity.ok(
                UsuarioMapper.desdeModelo(usuario)
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> cerrarSesion(
            HttpServletRequest request) {

        var sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }

        return ResponseEntity.noContent().build();
    }
}
