const clave = "trucktrack.jwt";

// La pestaña conserva el token al recargar y lo descarta al cerrar sesión.
export function guardarToken(token) {
    if (token) sessionStorage.setItem(clave, token);
    else sessionStorage.removeItem(clave);
}

export async function apiFetch(url, opciones = {}) {
    const headers = new Headers(opciones.headers);
    const token = sessionStorage.getItem(clave);
    const destino = new URL(url, window.location.origin);
    // Nunca enviar la credencial a mapas ni a otros servicios externos.
    if (![window.location.origin, "http://localhost:8080"].includes(destino.origin)
        || !destino.pathname.startsWith("/api/")) throw new Error("Destino de API no permitido");
    const publica = ["/api/v1/auth/login", "/api/v1/auth/register"].includes(destino.pathname);
    if (token && !publica) headers.set("Authorization", "Bearer " + token);
    const respuesta = await fetch(destino, { ...opciones, headers });
    if (respuesta.status === 401 && !publica && token === sessionStorage.getItem(clave)) {
        guardarToken(null);
        if (window.location.pathname !== "/login") window.location.replace("/login");
    }
    return respuesta;
}
