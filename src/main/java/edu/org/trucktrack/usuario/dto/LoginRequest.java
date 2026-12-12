
package edu.org.trucktrack.usuario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO (Data Transfer Object).
 * Representa los datos que el cliente envía
 * al endpoint POST /api/v1/auth/login.
 *
 * SOLID (S): su única responsabilidad es
 * transportar los datos de autenticación.
 */
public record LoginRequest(
        @NotBlank(message = "El nombre de usuario es obligatorio")
        @Size(max = 50, message = "El nombre de usuario no puede superar 50 caracteres")
        String username,

        @NotBlank(message = "La clave es obligatoria")
        @Size(max = 255, message = "La clave no puede superar 255 caracteres")
        String password
) {
}
