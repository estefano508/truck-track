import { apiFetch } from "./apiClient";

const API_URL = "/api/conductores";

// Procesa las respuestas del servidor.
// Normaliza la respuesta del servlet antes de devolverla a la interfaz.
async function procesarRespuesta(respuesta) {
    const contenido = await respuesta.text();

    let resultado = null;

    if (contenido) {
        try {
            resultado = JSON.parse(contenido);
        } catch {
            resultado = contenido;
        }
    }

    if (!respuesta.ok) {
        const mensaje =
            resultado?.mensaje ||
            resultado?.error ||
            resultado ||
            `Error HTTP: ${respuesta.status}`;

        throw Object.assign(new Error(mensaje), { campos: resultado?.campos });
    }

    return resultado;
}

// Consultar todos los conductores con filtros opcionales.
export async function listarConductores(filtros = {}, pagina = 0) {
    const parametros = new URLSearchParams({ pagina, limite: 20 });

    if (filtros.placa) {
        parametros.append("placa", filtros.placa);
    }

    if (filtros.ruta) {
        parametros.append("ruta", filtros.ruta);
    }

    if (filtros.estado) {
        parametros.append("estado", filtros.estado);
    }

    const url = parametros.toString()
        ? `${API_URL}?${parametros.toString()}`
        : API_URL;

    const respuesta = await apiFetch(url);

    return { filas: await procesarRespuesta(respuesta), total: Number(respuesta.headers.get("X-Total-Count")) };
}

// Consultar un conductor por su ID.
export async function obtenerConductor(id) {
    const respuesta = await apiFetch(`${API_URL}/${id}`);

    return procesarRespuesta(respuesta);
}

// Registrar un conductor.
export async function registrarConductor(datos) {
    const respuesta = await apiFetch(API_URL, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(datos)
    });

    return procesarRespuesta(respuesta);
}

// Actualizar un conductor.
export async function actualizarConductor(id, datos) {
    const respuesta = await apiFetch(`${API_URL}/${id}`, {
        method: "PUT",
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(datos)
    });

    return procesarRespuesta(respuesta);
}

// Eliminar un conductor.
export async function eliminarConductor(id) {
    const respuesta = await apiFetch(`${API_URL}/${id}`, {
        method: "DELETE"
    });

    return procesarRespuesta(respuesta);
}
