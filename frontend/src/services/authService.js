import { apiFetch, guardarToken } from "./apiClient";
const API_URL = "http://localhost:8080/api/v1/auth";

// Recupera los mensajes del servidor de autenticación.
async function procesarRespuesta(respuesta) {
    const resultado = await respuesta.json().catch(() => ({}));

    if (!respuesta.ok) {
        throw Object.assign(new Error(resultado.error || `Error HTTP: ${respuesta.status}`), { campos: resultado.campos });
    }

    return resultado;
}

export async function iniciarSesion(datos) {
    const respuesta = await apiFetch(`${API_URL}/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        credentials: "include",
        body: JSON.stringify(datos)
    });

    const { token, ...perfil } = await procesarRespuesta(respuesta);
    guardarToken(token);
    return perfil;
}

export async function obtenerUsuarioActual() {
    const respuesta = await apiFetch(`${API_URL}/me`, {
        headers: { Accept: "application/json" },
        credentials: "include"
    });
    return procesarRespuesta(respuesta);
}

export async function registrarUsuario(datos) {
    const respuesta = await apiFetch(`${API_URL}/register`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(datos)
    });

    return procesarRespuesta(respuesta);
}

export async function cerrarSesion() {
    try {
        await apiFetch(`${API_URL}/logout`, { method: "POST" });
    } finally {
        guardarToken(null);
    }
}
