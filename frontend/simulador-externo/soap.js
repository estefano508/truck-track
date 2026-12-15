const campos = ["id", "placa", "nombre", "apellido", "cedula", "correo"];
const ns = "https://trucktrack.edu.org/conductores";

// Una fila por línea física conserva la numeración del informe, incluso con comas entre comillas.
function columnas(linea, numero) {
    const valores = [];
    let dato = "", comillas = false, cerrado = false;
    for (let i = 0; i < linea.length; i++) {
        const c = linea[i];
        if (comillas && c === '"' && linea[i+1] === '"') { dato += '"'; i++; }
        else if (comillas && c === '"') { comillas = false; cerrado = true; }
        else if (comillas) dato += c;
        else if (c === ",") { valores.push(dato); dato = ""; cerrado = false; }
        else if (cerrado || (c === '"' && dato)) throw new Error("Comillas inválidas en la línea " + numero);
        else if (c === '"') comillas = true;
        else dato += c;
    }
    if (comillas) throw new Error("Comillas sin cerrar en la línea " + numero);
    return [...valores, dato];
}

export function leerCSV(texto) {
    const lineas = texto.replace(/^\uFEFF/, "").split(/\r\n?|\n/);
    const titulos = columnas(lineas.shift(), 1).map(c => c.trim().toLowerCase());
    if (titulos.length !== campos.length || campos.some(c => !titulos.includes(c)))
        throw new Error("La cabecera debe incluir " + campos.join(", "));
    if (lineas.at(-1) === "") lineas.pop();
    if (!lineas.length || lineas.length > 500000) throw new Error("Selecciona entre 1 y 500.000 filas.");
    const orden = campos.map(c => titulos.indexOf(c));
    return lineas.map((linea, n) => {
        const valores = columnas(linea, n+2);
        // Las filas incompletas llegan al validador para quedar en el reporte.
        if (valores.length !== campos.length) return campos.map(() => "");
        return orden.map(posicion => valores[posicion]);
    });
}

function campo(nombre, valor) {
    const seguro = String(valor).replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;");
    return "<" + nombre + ">" + seguro + "</" + nombre + ">";
}

export function sobre(operacion, clave, id, lote) {
    let cuerpo = campo("credencial", clave) + campo("cargaId", id);
    if (lote) {
        cuerpo += campo("archivo", lote.archivo) + campo("total", lote.total) + campo("primeraLinea", lote.primeraLinea);
        for (const fila of lote.filas) {
            cuerpo += "<conductor>" + campos.map((c,i) => campo(c, fila[i])).join("") + "</conductor>";
        }
    }
    const nodo = operacion + "Request";
    return '<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/"><s:Body><' + nodo +
        ' xmlns="' + ns + '">' + cuerpo + '</' + nodo + '></s:Body></s:Envelope>';
}

// La clave viaja en el sobre y en el filtro HTTP común a los servicios de conductores.
export async function solicitud(clave, id, lote) {
    const operacion = lote ? "enviarLote" : "consultarCarga";
    const respuesta = await fetch("/ws/conductores", {
        method: "POST", headers: { "Content-Type": "text/xml; charset=UTF-8", Authorization: "Bearer " + clave },
        body: sobre(operacion, clave, id, lote), signal: AbortSignal.timeout(120000)
    });
    const xml = new DOMParser().parseFromString(await respuesta.text(), "application/xml");
    const fallo = xml.getElementsByTagNameNS("*", "faultstring")[0];
    const resultado = xml.getElementsByTagNameNS(ns, operacion + "Response")[0];
    if (fallo || !respuesta.ok || !resultado) throw new Error(fallo?.textContent || "Respuesta SOAP inválida. HTTP " + respuesta.status);
    const leer = (nodo, nombre) => nodo.getElementsByTagNameNS(ns, nombre)[0].textContent;
    return {
        id: leer(resultado, "cargaId"), estado: leer(resultado, "estado"),
        total: Number(leer(resultado, "total")), insertadas: Number(leer(resultado, "insertadas")),
        duplicadas: Number(leer(resultado, "duplicadas")), rechazadas: Number(leer(resultado, "rechazadas")),
        errores: Array.from(resultado.getElementsByTagNameNS(ns, "error"), nodo => ({
            linea: leer(nodo, "linea"), tipo: leer(nodo, "tipo"), mensaje: leer(nodo, "mensaje")
        }))
    };
}
