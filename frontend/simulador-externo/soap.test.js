import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { leerCSV, sobre } from "./soap.js";

// Los mismos archivos usados en la presentación pasan por el lector del navegador.
test("archivos de entrega y tamaño de lote", () => {
    for (const total of [10000, 50000]) {
        const datos = readFileSync(new URL("../../datos/conductores_" + total + ".csv", import.meta.url), "utf8");
        const filas = leerCSV(datos);
        assert.equal(filas.length, total);
        const xml = sobre("enviarLote", "abc&<", 0, { archivo: "a.csv", total, primeraLinea: 2, filas: filas.slice(0,1000) });
        assert.equal(xml.match(/<conductor>/g).length, 1000);
        assert.ok(xml.includes("<credencial>abc&amp;&lt;</credencial>"));
        assert.ok(!xml.includes("undefined"));
    }
});

test("ordena columnas y conserva comillas, acentos y campos vacíos", () => {
    const datos = '\uFEFFplaca,id,nombre,apellido,correo,cedula\r\nABC,1,"José, Luis","Pe""ña",,123\r\n';
    assert.deepEqual(leerCSV(datos), [["1","ABC","José, Luis",'Pe"ña',"123",""]]);
    assert.throws(() => leerCSV("id,placa\n1,ABC"));
    assert.throws(() => leerCSV(datos + '"incompleto'));
});
