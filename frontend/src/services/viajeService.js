import { apiFetch } from "./apiClient";
const API_URL = "/api/v1/viajes";

// Incluye la sesión y traduce los errores del servicio de viajes.
async function solicitar(ruta, opciones = {}) {
    const respuesta = await apiFetch(`${API_URL}${ruta}`, {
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
        throw Object.assign(new Error(datos.mensaje || datos.error || `Error HTTP ${respuesta.status}`), { campos: datos.campos });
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

// Cada carga se identifica dentro de su viaje para mantener la relación maestro-detalle.
export const editarEntrega = (id, datos) => solicitar("/" + id, { method: "PUT", body: JSON.stringify(datos) });
export const eliminarViaje = id => solicitar("/" + id, { method: "DELETE" });
export const listarCargas = id => solicitar("/" + id + "/combustible");
export const editarCarga = (id, carga, datos) => solicitar("/" + id + "/combustible/" + carga,
    { method: "PUT", body: JSON.stringify(datos) });
export const eliminarCarga = (id, carga) => solicitar("/" + id + "/combustible/" + carga, { method: "DELETE" });
