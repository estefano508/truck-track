import { useFormulario } from "../src/validacion/useFormulario";
import { simulador } from "../src/validacion/esquemas";
import { useWatch } from "react-hook-form";
import { useState } from "react";
import { leerCSV, solicitud } from "./soap";
import "./estilo.css";

const numero = new Intl.NumberFormat("es-EC");
const contador = n => numero.format(n || 0);

export default function Simulador() {
    const form = useFormulario(simulador, { clave: "", tamano: "1000" });
    const clave = useWatch({ control: form.control, name: "clave" });
    const [id, identificar] = useState("");
    const [resultado, mostrar] = useState(null);
    const [activo, bloquear] = useState(false);
    const [mensaje, avisar] = useState("");
    const [errores, reportar] = useState([]);
    const [pagina, ir] = useState(0);

    async function ejecutar({ archivo, tamano, clave }) {
        bloquear(true); avisar(""); reportar([]); ir(0); mostrar(null);
        try {
            // Si falla la cabecera o el formato CSV, la corrección corresponde al archivo.
            let filas;
            try { filas = leerCSV(await archivo.text()); }
            catch (error) { form.setError("archivo", { message: error.message }); return; }
            const limite = Number(tamano);
            const inicio = performance.now();
            const incidencias = [];
            let carga = 0;
            identificar("");
            // Esperar la confirmación evita que dos solicitudes usen el mismo desplazamiento.
            for (let n = 0; n < filas.length; n += limite) {
                const actual = await solicitud(clave, carga, {
                    archivo: archivo.name, total: filas.length, primeraLinea: n+2, filas: filas.slice(n,n+limite)
                });
                carga = actual.id;
                identificar(carga);
                incidencias.push(...actual.errores);
                if (actual.errores.length) reportar([...incidencias]);
                mostrar({ ...actual, lote: 1+n/limite, lotes: Math.ceil(filas.length/limite),
                    segundos: (performance.now()-inicio)/1000 });
            }
            const segundos = (performance.now()-inicio)/1000;
            const final = await solicitud(clave, carga);
            mostrar({ ...final, segundos, lote: Math.ceil(filas.length/limite), lotes: Math.ceil(filas.length/limite) });
        } catch (e) {
            avisar(e.message + " Revisa el historial antes de repetir el envío.");
        } finally { bloquear(false); }
    }

    const procesadas = resultado ? resultado.insertadas + resultado.duplicadas + resultado.rechazadas : 0;
    const porcentaje = resultado ? 100 * procesadas/resultado.total : 0;
    return <>
        <header><strong><b>▲</b> ANDES TRANSPORTE</strong><a href="/ws/conductores?wsdl" target="_blank" rel="noreferrer">Contrato WSDL ↗</a></header>
        <main>
            <small>SISTEMA EXTERNO · SIMULADOR SOAP</small>
            <h1>Envío de conductores</h1>
            <div className="columnas">
                <form noValidate onSubmit={evento => form.enviar(ejecutar)(evento)}>
                    <h2>Preparar carga</h2>
                    <fieldset disabled={activo}>
                        <label>Credencial SOAP<input type="password" autoComplete="off" required {...form.campo("clave")} />{form.aviso("clave")}</label>
                        <label>Archivo CSV<input type="file" accept=".csv,text/csv" {...form.campo("archivo")} />{form.aviso("archivo")}</label>
                        <p>CSV UTF-8 con id, placa, nombre, apellido, cedula y correo.</p>
                        <label>Filas por lote<input type="number" min="1" max="1000" step="1" required {...form.campo("tamano")} />{form.aviso("tamano")}</label>
                        <button disabled={form.bloqueado}>Enviar lotes →</button>
                    </fieldset>
                </form>
                <section aria-live="polite">
                    <small>{resultado ? "CARGA #" + resultado.id : "CONTROL DE ENVÍO"}</small>
                    <h2>{activo ? "Procesando…" : resultado?.estado.replaceAll("_", " ") || "Sin carga seleccionada"}</h2>
                    <div className="par"><strong>{contador(procesadas)} de {contador(resultado?.total)} filas</strong><span>{porcentaje.toFixed(1)} %</span></div>
                    <progress max="100" value={porcentaje} />
                    <div className="cifras">{["insertadas","duplicadas","rechazadas"].map(c =>
                        <div key={c}><strong>{contador(resultado?.[c])}</strong>{c}</div>)}</div>
                    {resultado?.lote && <p>Lote {resultado.lote} de {resultado.lotes} · {resultado.segundos.toFixed(2)} s · {contador(Math.round(procesadas/resultado.segundos))} filas/s</p>}
                    <div className="par">
                        <label>ID de carga<input type="number" min="1" disabled={activo} value={id} onChange={e=>identificar(e.target.value)} />
                            {id && !/^[1-9]\d*$/.test(id) && <small role="alert">Ingresa un entero positivo.</small>}</label>
                        <button disabled={activo || !/^[!-~]+$/.test(clave) || !/^[1-9]\d*$/.test(id)} onClick={async () => {
                            bloquear(true); avisar("");
                            try {
                                const resumen = await solicitud(clave, id);
                                if (resultado?.id !== id) { reportar([]); ir(0); }
                                mostrar(resumen);
                            } catch (e) { avisar(e.message); }
                            finally { bloquear(false); }
                        }}>Consultar carga</button>
                    </div>
                    {mensaje && <p role="alert">{mensaje}</p>}
                </section>
            </div>
            {errores.length > 0 && <section>
                <h2>Incidencias del envío · {contador(errores.length)}</h2>
                <table><thead><tr><th>Línea</th><th>Resultado</th><th>Motivo</th></tr></thead>
                <tbody>{errores.slice(pagina*20,pagina*20+20).map(e=><tr key={e.linea}><td>{e.linea}</td><td>{e.tipo}</td><td>{e.mensaje}</td></tr>)}</tbody></table>
                <div className="par"><button disabled={!pagina} onClick={()=>ir(pagina-1)}>Anterior</button>
                <button disabled={(pagina+1)*20 >= errores.length} onClick={()=>ir(pagina+1)}>Siguiente</button></div>
            </section>}
        </main>
    </>;
}
