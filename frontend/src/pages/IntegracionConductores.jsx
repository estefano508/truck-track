import { useFormulario } from "../validacion/useFormulario";
import { externo, csv, filtrosExternos } from "../validacion/esquemas";
import HistorialCargas from "../components/integracion/HistorialCargas";
import { apiFetch } from "../services/apiClient";
import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import MarcaFlota from "../components/MarcaFlota";
import Icono from "../components/Icono";
import BotonCerrarSesion from "../components/BotonCerrarSesion";
import "../styles/operaciones.css";
import "../styles/integracion.css";

const API = "/api/v1/integracion-conductores";
const LIMITE = 25;
const CAMPOS = {
    id: "ID", placa: "Placa", nombre: "Nombre", apellido: "Apellido", cedula: "Cédula", correo: "Correo"
};
const FILTROS = ["nombre", "apellido", "cedula", "placa"];
const METRICAS = [
    ["csvBytes", "CSV (bytes)"], ["solicitudBytes", "Solicitud SOAP (bytes)"],
    ["respuestaBytes", "Respuesta SOAP (bytes)"], ["recibidos", "Recibidos"],
    ["registrados", "Registrados"], ["duplicados", "Duplicados"], ["rechazados", "Rechazados"],
    ["soapHttpMs", "Ida y vuelta SOAP (ms)"], ["sobrecargaEstimadaMs", "Sobrecarga SOAP estimada (ms)"],
    ["lecturaMs", "Lectura (ms)"], ["insercionMs", "PostgreSQL (ms)"],
    ["totalServidorMs", "Servidor (ms)"], ["totalMs", "Total del ensayo (ms)"],
    ["heapMaxBytes", "Heap JVM (bytes)"], ["cpuHiloMs", "CPU del hilo (ms)"]
];
const numero = new Intl.NumberFormat("es-EC");
const decimal = new Intl.NumberFormat("es-EC", { maximumFractionDigits: 1 });

// Centraliza el manejo de errores de la API intermediaria.
async function consultar(ruta = "", opciones = {}) {
    const respuesta = await apiFetch(API + ruta, { credentials: "include", ...opciones });
    if (respuesta.status === 204) return null;
    const contenido = await respuesta.json().catch(() => ({}));
    if (!respuesta.ok) throw Object.assign(new Error(contenido.error || `Error HTTP ${respuesta.status}`), { campos: contenido.campos });
    return contenido;
}

// Alinea los indicadores de cada ejecución para comparar los modos de inserción.
function TablaEnsayos({ ensayos }) {
    return (
        <section className="panel-blanco integracion-panel">
            <h2>Comparar importaciones</h2>
            {ensayos.length === 0 ? <p>El historial se llena al importar un CSV.</p> : (
                <div className="tabla-reportes-scroll">
                    <table className="tabla-reportes">
                        <thead><tr>
                            <th scope="col">Archivo y modo</th><th scope="col">Estado</th>
                            {METRICAS.map(([campo, etiqueta]) => <th scope="col" key={campo}>{etiqueta}</th>)}
                        </tr></thead>
                        <tbody>{ensayos.map((e) => (
                            <tr key={e.id}>
                                <td>
                                    <strong>{e.archivo}</strong>
                                    <small>{e.modo} · {e.sinGuardar ? "Reversión" : "Persistente"}</small>
                                    <small>{new Date(e.iniciado).toLocaleString("es-EC")}</small>
                                </td>
                                <td>{e.estado}{e.error && <small>{e.error}</small>}</td>
                                {METRICAS.map(([campo]) => {
                                    const valor = e.resultado[campo] ?? e[campo];
                                    return <td key={campo}>{valor == null || valor < 0 ? "—" : valor.toLocaleString("es-EC")}</td>;
                                })}
                            </tr>
                        ))}</tbody>
                    </table>
                </div>
            )}
        </section>
    );
}

function SeguimientoImportacion({ ensayo }) {
    if (!ensayo) return null;

    const { progreso, resultado, estado, error } = ensayo;
    const porcentaje = estado === "Completada" ? 100 : progreso?.porcentaje ?? 0;
    const registrados = resultado.registrados ?? progreso?.registrados ?? 0;
    const duplicados = resultado.duplicados ?? progreso?.duplicados ?? 0;
    const rechazados = resultado.rechazados ?? progreso?.rechazados ?? 0;
    const leidos = resultado.recibidos ?? progreso?.recibidos ?? 0;
    const ram = progreso?.ramPorcentaje;
    const fallo = estado === "Error" || estado === "Timeout";
    const fase = estado !== "En curso" ? estado
        : !progreso ? "Preparando solicitud SOAP"
            : porcentaje === 99 ? "Finalizando importación" : "Procesando CSV";
    const minutos = Math.floor(ensayo.totalMs / 60000);
    const segundos = decimal.format(Math.floor((ensayo.totalMs % 60000) / 100) / 10);

    return (
        <section className="panel-blanco integracion-panel" aria-labelledby="seguimiento-titulo">
            <div className="integracion-seguimiento-cabecera">
                <h2 id="seguimiento-titulo">Seguimiento de la importación</h2>
                <strong>{porcentaje}%</strong>
            </div>
            <p className="integracion-archivo">{ensayo.archivo}</p>
            <p role="status">{fase}</p>
            <progress className="integracion-progreso" aria-labelledby="seguimiento-titulo"
                max={100} value={porcentaje} data-estado={estado} />
            <div className="integracion-metricas">
                <article className="integracion-metrica integracion-metrica-tiempo">
                    <h3>Tiempo transcurrido</h3>
                    <strong>{minutos > 0 && `${minutos} min `}{segundos} s</strong>
                </article>
                <article className="integracion-metrica integracion-metrica-datos">
                    <h3>Filas procesadas</h3>
                    <strong>{numero.format(registrados + duplicados + rechazados)}</strong>
                    <small>{numero.format(leidos)} leídas · {numero.format(registrados)} aceptadas · {numero.format(duplicados)} duplicadas</small>
                    {estado === "Completada" && ensayo.sinGuardar && <small>Ensayo con reversión</small>}
                </article>
                <article className="integracion-metrica integracion-metrica-ram">
                    <h3>RAM de Java</h3>
                    <strong>{ram == null ? "—" : `${decimal.format(ram)}%`}</strong>
                    <small>Pico observado del heap respecto a su límite</small>
                </article>
                <article className="integracion-metrica integracion-metrica-errores">
                    <h3>Errores encontrados</h3>
                    <strong>{numero.format(rechazados + Number(fallo))}</strong>
                    {error && <small>{error}</small>}
                    {rechazados > 0 && (
                        <details>
                            <summary>{numero.format(rechazados)} filas rechazadas</summary>
                            <ul>{Object.entries(progreso?.motivos ?? {}).map(([motivo, cantidad]) => (
                                <li key={motivo}>{motivo} ({numero.format(cantidad)})</li>
                            ))}</ul>
                        </details>
                    )}
                </article>
            </div>
        </section>
    );
}

export default function IntegracionConductores() {
    const alta = useFormulario(externo);
    const ensayoCsv = useFormulario(csv);
    const busqueda = useFormulario(filtrosExternos, { nombre: "", apellido: "", cedula: "", placa: "" });
    const [filtros, setFiltros] = useState({});
    const [pagina, setPagina] = useState(0);
    const [directorio, setDirectorio] = useState({ conductores: [], total: 0 });
    const [ensayos, setEnsayos] = useState([]);
    // Un enlace directo no admite la cabecera Bearer de la API.
    async function exportar() {
        try {
            const respuesta = await apiFetch(`${API}/csv?${parametros}`);
            if (!respuesta.ok) throw new Error("No se pudo exportar el directorio");
            const enlace = document.createElement("a");
            enlace.href = URL.createObjectURL(await respuesta.blob());
            enlace.download = "conductores.csv";
            enlace.click();
            setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
        } catch (error) {
            setMensaje(error.message);
        }
    }

    const [mensaje, setMensaje] = useState("");
    const [ocupado, setOcupado] = useState(false);
    const [cancelando, setCancelando] = useState(null);
    const revisionEnsayos = useRef(0);
    const activo = ensayos.find((e) => e.estado === "En curso");
    const ultimaEjecucion = ensayos[0]?.estado;
    const parametros = new URLSearchParams(filtros).toString();

    // Actualiza el directorio al navegar y tras finalizar una importación.
    useEffect(() => {
        const control = new AbortController();
        const query = new URLSearchParams(filtros);
        query.set("pagina", pagina);
        query.set("limite", LIMITE);
        consultar(`?${query}`, { signal: control.signal })
            .then(setDirectorio)
            .catch((error) => { if (error.name !== "AbortError") setMensaje(error.message); });
        return () => control.abort();
    }, [filtros, pagina, ultimaEjecucion]);

    // Consulta el estado periódicamente sin bloquear el uso de la pantalla.
    useEffect(() => {
        const control = new AbortController();
        let temporizador;
        async function actualizar() {
            const revision = revisionEnsayos.current;
            try {
                const lista = await consultar("/ensayos", { signal: control.signal });
                if (!control.signal.aborted && revision === revisionEnsayos.current) setEnsayos(lista);
            } catch (error) {
                if (!control.signal.aborted) setMensaje(error.message);
            } finally {
                if (!control.signal.aborted) temporizador = setTimeout(actualizar, 1500);
            }
        }
        actualizar();
        return () => {
            control.abort();
            clearTimeout(temporizador);
        };
    }, []);

    async function registrar(datos) {
        setOcupado(true);
        try {
            await consultar("", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(datos)
            });
            alta.reset();
            setMensaje("Conductor registrado.");
            setPagina(0);
            setFiltros((actuales) => ({ ...actuales }));

        } finally {
            setOcupado(false);
        }
    }

    async function importar({ archivo }, evento) {
        const formulario = evento.target;
        const datos = new FormData(formulario);
        datos.set("archivo", archivo);
        for (const campo of ["prueba", "sinGuardar"]) datos.set(campo, String(datos.has(campo)));
        setOcupado(true);
        try {
            const ensayo = await consultar("/ensayos", { method: "POST", body: datos });
            revisionEnsayos.current++;
            setEnsayos((actuales) => actuales.some((e) => e.id === ensayo.id) ? actuales : [ensayo, ...actuales]);
            setCancelando(null);
            setMensaje("Importación iniciada.");
            formulario.reset();
            ensayoCsv.reset();
        } catch (error) {
            ensayoCsv.setError("archivo", { message: error.message });
        } finally {
            setOcupado(false);
        }
    }

    async function cancelar() {
        setCancelando(activo.id);
        try {
            await consultar(`/ensayos/${activo.id}/cancelar`, { method: "POST" });
            setMensaje("Cancelación solicitada.");
        } catch (error) {
            setMensaje(error.message);
            setCancelando(null);
        }
    }

    function buscar(datos) {
        setPagina(0);
        setFiltros(datos);
    }

    return (
        <main className="operaciones-app integracion">
            <aside className="operaciones-sidebar">
                <MarcaFlota />
                <nav aria-label="Navegación principal">
                    <Link className="sidebar-enlace" to="/operaciones"><Icono nombre="route" /> Operaciones</Link>
                    <Link className="sidebar-enlace" to="/conductores"><Icono nombre="users" /> Conductores</Link>
                    <Link className="sidebar-enlace sidebar-enlace-activo" to="/conductores/soap" aria-current="page">Integración SOAP</Link>
                </nav>
            </aside>
            <div className="operaciones-principal">
                <header className="operaciones-header">
                    <div className="breadcrumbs"><span>Conductores</span><b>/</b><strong>Integración SOAP</strong></div>
                    <BotonCerrarSesion />
                </header>
                <div className="operaciones-contenido integracion-contenido">
                    <section className="operaciones-hero">
                        <div><h1>Integración de Conductores SOAP</h1><p>Directorio de conductores de la empresa externa.</p></div>
                        <div className="integracion-acciones">
                            <a className="boton-outline" href="http://localhost:5174" target="_blank" rel="noreferrer">Abrir simulador externo</a>
                            <a className="boton-outline" href="/ws/conductores.wsdl" target="_blank" rel="noreferrer">Ver WSDL</a>
                        </div>
                    </section>
                    {mensaje && <p className="aviso operaciones-aviso" role="status">{mensaje}</p>}
                    <HistorialCargas actualizarDirectorio={() => setFiltros(previos => ({ ...previos }))} />
                    <div className="integracion-formularios">
                        <form className="panel-blanco integracion-panel" noValidate onSubmit={alta.enviar(registrar)}>
                            <h2>Registrar conductor</h2>
                            <div className="integracion-campos">
                                {Object.entries(CAMPOS).map(([campo, etiqueta]) => (
                                    <label key={campo}>{etiqueta}
                                        <input {...alta.campo(campo)} type={campo === "correo" ? "email" : "text"}
                                            maxLength={{ id: 80, placa: 8, cedula: 10, correo: 254 }[campo] ?? 120} required />
                                        {alta.aviso(campo)}
                                    </label>
                                ))}
                            </div>
                            {alta.aviso("root")}
                            <button className="boton-verde" disabled={ocupado || alta.bloqueado}>Registrar</button>
                        </form>
                        <form className="panel-blanco integracion-panel" noValidate onSubmit={evento => ensayoCsv.enviar(importar)(evento)}>
                            <h2>Ensayo de archivo completo</h2>
                            <p>Para enviar una llamada SOAP por cada lote, abre el simulador externo.</p>
                            <p>UTF-8, hasta 24 MiB y 500.000 filas. El formato abreviado requiere activar datos de prueba.</p>
                            <label>Archivo CSV<input {...ensayoCsv.campo("archivo")} type="file" accept=".csv,text/csv" required />{ensayoCsv.aviso("archivo")}</label>
                            <label>Modo<select name="lotes"><option value="false">JDBC fila por fila</option><option value="true">JDBC en lotes de 500</option></select></label>
                            <label className="integracion-check"><input name="prueba" type="checkbox" /> Generar datos faltantes de prueba</label>
                            <label className="integracion-check"><input name="sinGuardar" type="checkbox" defaultChecked /> Revertir al finalizar el ensayo</label>
                            <div className="integracion-acciones">
                                <button className="boton-verde" disabled={ocupado || Boolean(activo) || ensayoCsv.bloqueado}>Importar</button>
                                {activo && <button type="button" className="boton-outline" onClick={cancelar} disabled={cancelando === activo.id}>Cancelar ensayo</button>}
                            </div>
                        </form>
                    </div>
                    <SeguimientoImportacion ensayo={ensayos[0]} />
                    <section className="panel-blanco integracion-panel">
                        <h2>Conductores registrados</h2>
                        <form noValidate onSubmit={busqueda.enviar(buscar)} className="integracion-filtros">
                            {FILTROS.map((campo) => <label key={campo}>{CAMPOS[campo]}<input {...busqueda.campo(campo)} maxLength={120} />{busqueda.aviso(campo)}</label>)}
                            <button className="boton-verde" disabled={busqueda.bloqueado}>Buscar</button>
                            <button type="button" className="boton-outline" onClick={exportar}>Exportar CSV</button>
                        </form>
                        <div className="tabla-reportes-scroll">
                            <table className="tabla-reportes">
                                <thead><tr>{Object.values(CAMPOS).map((etiqueta) => <th scope="col" key={etiqueta}>{etiqueta}</th>)}</tr></thead>
                                <tbody>
                                    {directorio.conductores.length === 0 && <tr><td colSpan={6}>Sin resultados.</td></tr>}
                                    {directorio.conductores.map((c) => (
                                        <tr key={c.id}>{Object.keys(CAMPOS).map((campo) => <td key={campo}>{c[campo]}</td>)}</tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                        <nav className="integracion-acciones" aria-label="Paginación del directorio">
                            <button className="boton-outline" disabled={pagina === 0} onClick={() => setPagina(pagina - 1)}>Anterior</button>
                            <span>Página {pagina + 1} · {directorio.total} registros</span>
                            <button className="boton-outline" disabled={(pagina + 1) * LIMITE >= directorio.total}
                                onClick={() => setPagina(pagina + 1)}>Siguiente</button>
                        </nav>
                    </section>
                    <TablaEnsayos ensayos={ensayos} />
                </div>
            </div>
        </main>
    );
}
