import { chromium } from "playwright-core";
import { preview } from "vite";
import assert from "node:assert/strict";

// Usar las dos compilaciones de producción en puertos locales y simular toda escritura.
const principal = await preview({ preview: { host: "127.0.0.1", port: 4273, strictPort: true } });
let simulador, navegador;
try {
    simulador = await preview({ root: "simulador-externo", preview: { host: "127.0.0.1", port: 4274, strictPort: true } });
    navegador = await chromium.launch({ channel: process.env.BROWSER_CHANNEL || "msedge", headless: true });
    const pagina = await navegador.newPage();
    pagina.setDefaultTimeout(10000);
    let rol = "ADMIN";
    const errores = [];
    pagina.on("pageerror", error => errores.push(error.message));
    await pagina.route("**/*", async ruta => {
        const enlace = new URL(ruta.request().url());
        if (enlace.pathname.startsWith("/api/")) {
            const headers = { "access-control-allow-origin": "http://127.0.0.1:4273",
                "access-control-allow-credentials": "true", "access-control-allow-headers": "content-type,authorization" };
            if (ruta.request().method() === "OPTIONS") return ruta.fulfill({ status: 204, headers });
            if (enlace.pathname.endsWith("/register")) return ruta.fulfill({ status: 409, headers,
                json: { error: "Duplicado", campos: { correo: "Correo ya registrado" } } });
            if (enlace.pathname.endsWith("/me")) return ruta.fulfill({ headers, json: { username: "ana", nombre: "Ana Torres", rol } });
            if (enlace.pathname === "/api/conductores" && enlace.searchParams.get("placa") === "PBA-1000")
                return ruta.fulfill({ headers, json: [{ id: 1, placa: "PBA-1000" }] });
            if (enlace.pathname.endsWith("/viajes")) return ruta.fulfill({ headers, json: [{
                id: 1, fechaInicio: "2026-12-14T10:00:00", estado: "EN_CURSO", origen: "Quito", destino: "Ibarra",
                kilometrajeInicio: 900, litrosCargados: 0, gastoCombustible: 0, destinatarioNombre: "José",
                destinatarioTelefono: "0991234567", cargaDescripcion: "Cajas", distanciaPrevistaKm: 120
            }] });
            if (enlace.pathname.endsWith("/integracion-conductores")) return ruta.fulfill({headers,json:{conductores:[],total:0}});
            return ruta.fulfill({ headers, json: [] });
        }
        if (enlace.hostname === "127.0.0.1" && ruta.request().method() === "GET") return ruta.continue();
        return ruta.abort();
    });
    const abrir = ruta => pagina.goto("http://127.0.0.1:4273" + ruta);
    const escribir = (nombre, valor) => pagina.locator('input[name="' + nombre + '"]').fill(valor);
    const habilitado = boton => pagina.getByRole("button", { name: boton, exact: true, disabled: false }).waitFor();
    await abrir("/login");
    await escribir("username", "ana");
    await escribir("password", "Prueba123");
    await habilitado("Iniciar sesión");
    await abrir("/registro");
    const registro = pagina.getByRole("button", { name: "Registrarme" });
    assert.ok(await registro.isDisabled());
    for (const [nombre,valor] of Object.entries({ nombreCompleto: "Ana Torres", correo: "ana@example.test",
        cedula: "0931811087", username: "ana", password: "Prueba123", confirmarClave: "Distinta1" })) await escribir(nombre,valor);
    await pagina.getByText("Las contraseñas no coinciden").waitFor();
    assert.ok(await registro.isDisabled());
    await escribir("confirmarClave","Prueba123");
    await habilitado("Registrarme");
    await registro.click();
    await pagina.getByText("Correo ya registrado").waitFor();
    assert.ok(await registro.isDisabled());
    await escribir("correo", "otra@example.test");
    await habilitado("Registrarme");
    await abrir("/conductores");
    await pagina.locator("#placa").fill("JBA-1234");
    await pagina.getByText(/Usa una placa ecuatoriana/).waitFor();
    await pagina.locator("#placa").fill("PBA-1000");
    await pagina.getByText("La placa ya está registrada").waitFor();
    await pagina.locator("#placa").fill("PBA-1234");
    await pagina.locator("#conductor").fill("Ana Pérez");
    await pagina.locator("#ruta").fill("Quito");
    await pagina.locator("#estado").selectOption("Activo");
    await habilitado("Agregar conductor");
    await abrir("/conductores/soap");
    for (const [nombre, valor] of Object.entries({ id: "EXT-1", nombre: "Ana", apellido: "Torres",
        placa: "PBA-1234", cedula: "0931811087", correo: "ana@example.test" })) {
        await pagina.locator('.integracion-campos input[name="' + nombre + '"]').fill(valor);
    }
    await habilitado("Registrar");
    await pagina.locator('input[type=file]').setInputFiles({ name:"datos.txt", mimeType:"text/plain", buffer:Buffer.from("datos") });
    await pagina.getByText("Selecciona un archivo CSV").waitFor();
    rol = "CONDUCTOR";
    await abrir("/operaciones");
    await escribir("litros", "2.5");
    await escribir("precio", "3.123");
    await pagina.getByText("Ingresa un número con hasta dos decimales").waitFor();
    await escribir("precio", "3.12");
    await habilitado("Guardar carga");
    await escribir("kilometrajeFinal", "800");
    await pagina.getByText(/El odómetro no puede ser inferior/).waitFor();
    await escribir("kilometrajeFinal", "901");
    await pagina.locator('input[name="fotoFinal"]').setInputFiles({name:"foto.png", mimeType:"image/png", buffer:Buffer.from("imagen")});
    await habilitado("Finalizar recorrido");
    await pagina.goto("http://127.0.0.1:4274");
    await escribir("clave","clave-local");
    await pagina.locator('input[type=file]').setInputFiles({ name:"datos.csv", mimeType:"text/csv", buffer:Buffer.from("id,placa") });
    await escribir("tamano","1001");
    await pagina.getByText("Usa entre 1 y 1.000 filas").waitFor();
    await escribir("tamano","100");
    await habilitado("Enviar lotes →");
    await pagina.getByRole("button", { name: "Enviar lotes →" }).click();
    await pagina.getByText(/La cabecera debe incluir/).waitFor();
    assert.deepEqual(errores, []);
    console.log("Registro, errores HTTP por campo, conductores, combustible, cierre y simulador verificados.");
} finally {
    await navegador?.close();
    simulador?.httpServer.close();
    principal.httpServer.close();
}
