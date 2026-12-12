const API_URL = "/api/v1/viajes";

// Incluye la sesión y traduce los errores del servicio de viajes.
async function solicitar(ruta, opciones = {}) {
    const respuesta = await fetch(`${API_URL}${ruta}`, {
        credentials: "include",
        ...opciones,
        headers: {
            Accept: "application/json",
            ...(opciones.body ? { "Content-Type": "application/json" } : {}),
            ...opciones.headers
        }
    });
    const datos = await respuesta.json().catch(() => ({}));
    if (!respuesta.ok) {
        throw new Error(datos.mensaje || datos.error || `Error HTTP ${respuesta.status}`);
    }
    return datos;
}

export function listarViajes() {
    return solicitar("");
}

export function listarNotificaciones() {
    return solicitar("/notificaciones");
}

export function crearViaje(datos) {
    return solicitar("", { method: "POST", body: JSON.stringify(datos) });
}

export function finalizarViaje(id, datos) {
    return solicitar(`/${id}/finalizar`, { method: "POST", body: JSON.stringify(datos) });
}

export function registrarCargaCombustible(id, datos) {
    return solicitar(`/${id}/combustible`, { method: "POST", body: JSON.stringify(datos) });
}

export function registrarAlertaRuta(id, datos) {
    return solicitar(`/${id}/alerta`, { method: "POST", body: JSON.stringify(datos) });
}
