const API_URL = "http://localhost:8080/api/v1/auth";

// Recupera los mensajes del servidor de autenticación.
async function procesarRespuesta(respuesta) {
    const resultado = await respuesta.json().catch(() => ({}));

    if (!respuesta.ok) {
        throw new Error(
            resultado.error || `Error HTTP: ${respuesta.status}`
        );
    }

    return resultado;
}

export async function iniciarSesion(datos) {
    const respuesta = await fetch(`${API_URL}/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        credentials: "include",
        body: JSON.stringify(datos)
    });

    return procesarRespuesta(respuesta);
}

export async function obtenerUsuarioActual() {
    const respuesta = await fetch(`${API_URL}/me`, {
        headers: { Accept: "application/json" },
        credentials: "include"
    });
    return procesarRespuesta(respuesta);
}

export async function registrarUsuario(datos) {
    const respuesta = await fetch(`${API_URL}/register`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(datos)
    });

    return procesarRespuesta(respuesta);
}

export async function cerrarSesion() {
    const respuesta = await fetch(`${API_URL}/logout`, {
        method: "POST",
        credentials: "include"
    });

    return procesarRespuesta(respuesta);
}
