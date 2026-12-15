import { createWriteStream } from "node:fs";
import { Readable } from "node:stream";
import { pipeline } from "node:stream/promises";

const [cantidad, destino, formato = "completo", modo = "valido", inicio = "0"] = process.argv.slice(2);
const filas = Number(cantidad);
// Permite generar conjuntos disjuntos para los tres emisores simultáneos.
const desplazamiento = Number(inicio) + (modo === "mixto" ? 10000 : 0);
if (!Number.isInteger(desplazamiento) || desplazamiento < 0 || desplazamiento + filas > 6000000 || !Number.isInteger(filas) || filas < 1 || filas > 500_000 || !["valido", "mixto"].includes(modo) || !destino || !["completo", "abreviado"].includes(formato)) {
    console.error("Uso: node scripts/generar-conductores-prueba.mjs <1-500000> <salida.csv> [completo|abreviado] [valido|mixto] [desplazamiento]");
    process.exitCode = 1;
} else {
    // Escribe en flujo y abre el destino en modo exclusivo para conservar archivos previos.
    await pipeline(Readable.from(generar(filas, formato)), createWriteStream(destino, { flags: "wx" }));
}

function* generar(filas, formato) {
    const completo = formato === "completo";
    yield completo ? "id,placa,nombre,apellido,cedula,correo\n" : "cedula,nombre_completo,correo\n";
    // El rango mixto empieza después de los 10 000 válidos para evitar colisiones entre archivos.
    for (let fila = 1; fila <= filas; fila++) {
        const caso = modo === "mixto" ? fila % 200 : -1;
        // En cada bloque de 200 se repite la fila anterior y se dañan otras tres filas.
        const i = desplazamiento + fila - 1 - (caso === 0 ? 1 : 0);
        const base = `17${String(i).padStart(7, "0")}`;
        const suma = [...base].reduce((previo, digito, posicion) => {
            const valor = Number(digito) * (posicion % 2 === 0 ? 2 : 1);
            return previo + (valor > 9 ? valor - 9 : valor);
        }, 0);
        const cedula = caso === 50 ? "invalida" : base + (10 - suma % 10) % 10;
        const grupo = Math.floor(i / 10000);
        const letras = String.fromCharCode(65 + Math.floor(grupo / 26), 65 + grupo % 26);
        const placa = `A${letras}-${String(i % 10000).padStart(4, "0")}`;
        const correo = caso === 100 ? "" : caso === 150 ? "sin-arroba" : `p${i}@example.test`;
        yield completo ? `T-${i},${placa},Prueba,Apellido,${cedula},${correo}\n`
            : `${cedula},Prueba Apellido,${correo}\n`;
    }
}
