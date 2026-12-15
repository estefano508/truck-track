import { chromium } from "playwright-core";
import { preview } from "vite";
import { execFileSync } from "node:child_process";
import { writeFileSync, mkdtempSync } from "node:fs";
import { resolve, join } from "node:path";
import assert from "node:assert/strict";

// Maven abre un servidor efímero y proporciona su credencial solo al proceso de prueba.
const [puerto, caso, loteTexto, destino] = process.argv.slice(2);
const clave = process.env.TRUCKTRACK_TEST_KEY;
assert.ok(/^soap_it_[a-f0-9]{32}$/.test(clave) && /^\d+$/.test(puerto));
const lote = Number(loteTexto);
const filas = caso === "C" ? 50000 : 10000;
const clientes = caso === "D" ? 3 : 1;
const carpeta = mkdtempSync(resolve("../target/csv-" + caso + "-"));
function archivo(indice) {
    if (caso === "A" || caso === "C") return resolve("../datos/conductores_" + filas + ".csv");
    const ruta = join(carpeta, caso + "-" + indice + ".csv");
    const base = { B100: 60000, B1000: 70000, D: 80000 }[caso] + indice * 10000;
    execFileSync(process.execPath, ["../scripts/generar-conductores-prueba.mjs", "10000", ruta, "completo", "valido", String(base)]);
    return ruta;
}

const csv = Array.from({ length: clientes }, (_, j) => archivo(j));
const servidor = await preview({ root: "simulador-externo", configFile: false,
    preview: { host: "127.0.0.1", port: 0, proxy: { "/ws": "http://127.0.0.1:" + puerto } } });
let navegador;
try {
    navegador = await chromium.launch({ channel: "msedge", headless: true });
    const paginas = await Promise.all(csv.map(async ruta => {
        const pagina = await navegador.newPage();
        // Se cuenta cada llamada del navegador sin reemplazar el transporte ni leer el secreto.
        await pagina.addInitScript(() => {
            const original = window.fetch.bind(window);
            const muestra = window.medicion = { llamadas: 0 };
            window.fetch = (url, opciones) => {
                if (url === "/ws/conductores") {
                    const tiempo = performance.timeOrigin + performance.now();
                    if (opciones.body.includes("<enviarLoteRequest")) {
                        muestra.inicio ??= tiempo;
                        muestra.llamadas++;
                    } else muestra.fin = tiempo;
                }
                return original(url, opciones);
            };
        });
        await pagina.goto("http://127.0.0.1:" + servidor.httpServer.address().port);
        await pagina.locator("[name=clave]").fill(clave);
        await pagina.locator("[name=archivo]").setInputFiles(ruta);
        await pagina.locator("[name=tamano]").fill(String(lote));
        await pagina.locator("form button:enabled").waitFor();
        return pagina;
    }));
    const tareas = paginas.map(async pagina => {
        await pagina.locator("form button").click();
        await pagina.waitForFunction(() => document.querySelector("[role=alert]") ||
            document.querySelector("section h2")?.textContent === "COMPLETADA", undefined, { timeout: 1800000 });
        const datos = await pagina.evaluate(() => ({ ...window.medicion,
            fallo: document.querySelector("[role=alert]")?.textContent,
            id: Number(document.querySelector("section input").value),
            pantalla: document.querySelector("section p")?.textContent }));
        if (datos.fallo) throw new Error(datos.fallo);
        assert.equal(datos.llamadas, filas / lote);
        assert.ok(datos.fin > datos.inicio && datos.id > 0);
        return datos;
    });
    const sesiones = await Promise.all(tareas);
    const inicio = Math.min(...sesiones.map(s => s.inicio));
    const fin = Math.max(...sesiones.map(s => s.fin));
    const solapamientoMs = Math.min(...sesiones.map(s => s.fin)) - Math.max(...sesiones.map(s => s.inicio));
    assert.ok(solapamientoMs > 0);
    const ms = fin - inicio;
    writeFileSync(destino, JSON.stringify({ caso, lote, filas: filas*clientes, ms,
        filasSegundo: filas*clientes*1000/ms, solapamientoMs, sesiones, edge: navegador.version() }, null, 2));
} finally {
    await navegador?.close();
    servidor.httpServer.close();
}
