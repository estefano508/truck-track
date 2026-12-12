package edu.org.trucktrack.usuario.dto;

public record UsuarioResponse(
        String username,
        String nombre,
        String rol,
        String correo
) {
}
