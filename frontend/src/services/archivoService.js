// Convierte el adjunto local al formato que recibe el servicio de viajes.
export function leerAdjunto(archivo) {
    if (!archivo) return Promise.resolve(null);
    if (archivo.size > 2 * 1024 * 1024) {
        return Promise.reject(new Error("El archivo debe pesar menos de 2 MB."));
    }
    if (!["image/jpeg", "image/png", "image/webp", "application/pdf"].includes(archivo.type)) {
        return Promise.reject(new Error("Usa una imagen JPG, PNG, WebP o un archivo PDF."));
    }
    return new Promise((resolve, reject) => {
        const lector = new FileReader();
        lector.onload = () => resolve(lector.result);
        lector.onerror = () => reject(new Error("No se pudo leer el archivo seleccionado."));
        lector.readAsDataURL(archivo);
    });
}
