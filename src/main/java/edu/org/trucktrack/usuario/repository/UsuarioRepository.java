
package edu.org.trucktrack.usuario.repository;

import edu.org.trucktrack.usuario.model.Usuario;

import java.util.Optional;

/**
 * Contrato de acceso a datos de usuarios.
 * Define las operaciones disponibles sin especificar
 * cómo se almacenan los datos.
 *
 * SOLID:
 * D: depende de abstracciones y no de implementaciones.
 * O: permite agregar nuevas implementaciones.
 * I: contiene únicamente los métodos necesarios.
 */
public interface UsuarioRepository {

    /**
     * Busca un usuario mediante su nombre de usuario.
     * Devuelve Optional vacío si no existe.
     */
    Optional<Usuario> findByUsername(String username);

    Usuario save(Usuario usuario);
}
