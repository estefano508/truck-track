package edu.org.trucktrack.usuario.mapper;

import edu.org.trucktrack.usuario.dto.UsuarioResponse;
import edu.org.trucktrack.usuario.model.Usuario;

public final class UsuarioMapper {

    private UsuarioMapper() {
    }

    public static UsuarioResponse desdeModelo(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getUsername(),
                usuario.getNombreCompleto(),
                usuario.getRol(),
                usuario.getCorreo()
        );
    }
}
