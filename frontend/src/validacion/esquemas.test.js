import test from "node:test";
import assert from "node:assert/strict";
import { registro, conductor, externo, combustible, entrega, inicio, cierre, simulador } from "./esquemas.js";

const persona = { username: "ana", nombreCompleto: "Ana Pérez", cedula: "0931811087",
    correo: "ana@example.test", password: "Prueba-123", confirmarClave: "Prueba-123" };
const envio = { cargaDescripcion: "Cajas", destinatarioNombre: "Jorge", destinatarioTelefono: "+593 99 123 4567" };
const foto = [{ name: "foto.png", type: "image/png", size: 1024 }];

// Verifica la ruta del error, además de comprobar que se rechaza el dato.
function rechaza(esquema, valores, campo) {
    const resultado = esquema.safeParse(valores);
    assert.equal(resultado.success, false);
    assert.ok(resultado.error.issues.some(e => e.path[0] === campo), campo);
}

test("registro y validación cruzada de contraseña", () => {
    assert.ok(registro.safeParse(persona).success);
    rechaza(registro, { ...persona, confirmarClave: "distinta" }, "confirmarClave");
    rechaza(registro, { ...persona, cedula: "0931811088" }, "cedula");
    rechaza(registro, { ...persona, password: "ñ".repeat(37) }, "password");
    rechaza(registro, { ...persona, correo: "sin-arroba" }, "correo");
});

test("campos compartidos por flota e integración", () => {
    const datos = { placa: "pba-1234", ruta: "Quito", conductor: "Ana Pérez", estado: "Activo" };
    assert.equal(conductor.parse(datos).placa, "PBA-1234");
    rechaza(conductor, { ...datos, placa: "JAA-1234" }, "placa");
    rechaza(conductor, { ...datos, conductor: "Ana3" }, "conductor");
    const fila = { ...persona, id: "EXT-1", placa: "PBA-1234", nombre: "Ana", apellido: "Pérez" };
    assert.ok(externo.safeParse(fila).success);
    rechaza(externo, { ...fila, id: "PRUEBA-123" }, "id");
});

test("no redondea importes inválidos ni convierte un campo vacío a cero", () => {
    const datos = { litros: "0.01", precio: "1.35" };
    assert.equal(combustible.parse(datos).precio, 1.35);
    for (const precio of ["", "0", "-2", "1e2", "1.234", "100000000"]) rechaza(combustible, { ...datos, precio }, "precio");
    rechaza(combustible, { ...datos, factura: [{ type: "application/pdf", size: 2097153 }] }, "factura");
});

test("rutas y odómetro de cierre", () => {
    const viaje = { ...envio, origen: "Quito", destino: "Ibarra", kilometrajeInicio: "0", rendimientoLitros: "9", fotoInicio: foto };
    assert.equal(inicio.parse(viaje).kilometrajeInicio, 0);
    rechaza(inicio, { ...viaje, destino: " quito " }, "destino");
    rechaza(entrega, { ...envio, destinatarioTelefono: "123" }, "destinatarioTelefono");
    rechaza(cierre(90), { kilometrajeFinal: "89", fotoFinal: foto }, "kilometrajeFinal");
    rechaza(cierre(90), { kilometrajeFinal: "90", fotoFinal: [] }, "fotoFinal");
});

test("archivo y tamaño de lote del simulador", () => {
    const datos = { clave: "prueba", tamano: "1000", archivo: [{ name: "carga.csv", size: 100 }] };
    assert.ok(simulador.safeParse(datos).success);
    rechaza(simulador, { ...datos, tamano: "1001" }, "tamano");
    rechaza(simulador, { ...datos, archivo: foto }, "archivo");
});
