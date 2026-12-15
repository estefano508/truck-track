import { apiFetch } from "./apiClient";
const API_URL = "/api/v1/accidentes";

// Centraliza las llamadas REST al análisis de accidentes.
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
        throw new Error(datos.mensaje || datos.detail || datos.error || `Error HTTP ${respuesta.status}`);
    }
    return datos;
}

export function analizarRuta(puntos, distanciaMetros = 500) {
    return solicitar("/ruta", {
        method: "POST",
        body: JSON.stringify({ puntos, distanciaMetros })
    });
}

export function simularAlertaEcu911(coordenadas) {
    return solicitar("/alerta-simulada", {
        method: "POST",
        body: JSON.stringify(coordenadas)
    });
}
