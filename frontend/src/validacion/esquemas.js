import { z } from "zod";
import { esCedulaEcuatoriana, esPlacaEcuatoriana } from "../services/validacionesEcuador.js";

// Compartimos las mismas reglas entre el alta, la edición y el detalle de un viaje.
const texto = max => z.string().trim().min(1, "Campo obligatorio").max(max, "Máximo " + max + " caracteres");
const correo = max => texto(max).email("Ingresa un correo válido");
const cedula = texto(10).refine(esCedulaEcuatoriana, "Ingresa una cédula ecuatoriana válida de 10 dígitos");
const placa = texto(8).toUpperCase().refine(esPlacaEcuatoriana, "Usa una placa ecuatoriana válida, por ejemplo PBA-1234");
const estado = z.string().refine(v => ["Activo", "Inactivo"].includes(v), "Selecciona un estado");
const clave = z.string().refine(v => v.trim().length > 0, "Ingresa la contraseña")
    .refine(v => new TextEncoder().encode(v).length <= 72, "La contraseña supera los 72 bytes de BCrypt");

export const login = z.object({ username: texto(50), password: clave });
export const registro = login.extend({
    nombreCompleto: texto(120), cedula, correo: correo(120),
    password: clave.refine(v => v.length >= 8, "Usa al menos 8 caracteres"),
    confirmarClave: z.string().min(1, "Repite la contraseña")
}).refine(v => v.password === v.confirmarClave, {
    path: ["confirmarClave"], message: "Las contraseñas no coinciden"
});

export const conductor = z.object({ placa, ruta: texto(150), estado,
    conductor: texto(120).regex(/^[\p{L} ]+$/u, "El nombre solo admite letras y espacios")
});
export const filtrosFlota = z.object({
    placa: z.union([z.literal(""), placa]), ruta: z.string().trim().max(150, "Máximo 150 caracteres"),
    estado: z.union([z.literal(""), estado])
});
export const externo = z.object({
    id: texto(80).regex(/^[A-Za-z0-9._-]+$/, "Usa letras, números, punto, guion o guion bajo")
        .refine(v => !v.startsWith("PRUEBA-"), "Este prefijo está reservado"),
    placa, nombre: texto(120), apellido: texto(120), cedula, correo: correo(254)
});
export const filtrosExternos = z.object({
    nombre: z.string().trim().max(120), apellido: z.string().trim().max(120),
    cedula: z.string().trim().regex(/^\d{0,10}$/, "Usa hasta 10 dígitos"),
    placa: z.string().trim().regex(/^[a-zA-Z0-9-]{0,8}$/, "Usa hasta 8 letras, dígitos o guiones")
});

// Valida la selección antes de convertir a Base64 y evita cargar archivos grandes en memoria.
function archivo(tipo) {
    return z.any().transform(lista => lista?.[0]).superRefine((a, contexto) => {
        const error = message => contexto.addIssue({ code: "custom", message });
        if (!a) {
            if (tipo !== "factura") error("Selecciona un archivo");
            return;
        }
        const limite = tipo === "csv" ? 24 : 2;
        if (!a.size || a.size > limite*1024*1024) error("Selecciona un archivo no vacío de hasta " + limite + " MiB");
        if (tipo === "csv") {
            if (!/\.csv$/i.test(a.name)) error("Selecciona un archivo CSV");
        } else if (!["image/jpeg","image/png","image/webp"].includes(a.type)
            && !(tipo === "factura" && a.type === "application/pdf")) {
            error(tipo === "factura" ? "Usa JPG, PNG, WebP o PDF" : "Usa JPG, PNG o WebP");
        }
    });
}
export const csv = z.object({ archivo: archivo("csv") });
export const simulador = csv.extend({
    clave: z.string().regex(/^[!-~]+$/, "Ingresa la credencial sin espacios"),
    tamano: z.string().regex(/^\d+$/, "Usa un número entero").refine(v => +v >= 1 && +v <= 1000, "Usa entre 1 y 1.000 filas")
});

function decimal(max, minimo = 0.01) {
    return z.string().regex(/^\d+(\.\d{1,2})?$/, "Ingresa un número con hasta dos decimales")
        .transform(Number).refine(v => v >= minimo && v <= max, "Ingresa un valor entre " + minimo + " y " + max);
}
export const combustible = z.object({
    litros: decimal(99999999.99), precio: decimal(99999999.99), factura: archivo("factura").optional()
});
export const entrega = z.object({
    cargaDescripcion: texto(500), destinatarioNombre: texto(120),
    destinatarioTelefono: texto(40).regex(/^\+?[\d ()-]+$/, "Usa dígitos y un prefijo opcional")
        .refine(v => /^\d{7,15}$/.test(v.replace(/\D/g,"")), "Ingresa entre 7 y 15 dígitos")
});
export const inicio = entrega.extend({
    origen: texto(300), destino: texto(300), rendimientoLitros: decimal(100, 0.1),
    kilometrajeInicio: decimal(9999999999.99, 0), fotoInicio: archivo("foto")
}).refine(v => v.origen.toLowerCase() !== v.destino.toLowerCase(), {
    path: ["destino"], message: "El destino debe ser distinto del origen"
});
export const cierre = inicial => z.object({
    kilometrajeFinal: decimal(9999999999.99, 0).refine(v => v >= inicial, "El odómetro no puede ser inferior a " + inicial + " km"),
    fotoFinal: archivo("foto")
});
