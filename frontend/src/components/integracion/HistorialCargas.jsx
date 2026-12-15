import { useEffect, useState } from "react";
import { apiFetch } from "../../services/apiClient";

const base = "/api/v1/integracion-conductores/cargas";

// Solo se solicitan los errores de la página seleccionada, incluso en archivos muy grandes.
function usePagina(ruta, version) {
    const [datos, guardar] = useState({});
    useEffect(() => {
        if (!ruta) return;
        const control = new AbortController();
        apiFetch(ruta, { signal: control.signal }).then(async respuesta => {
            if (!respuesta.ok) throw new Error("No se pudo consultar el historial");
            const filas = await respuesta.json();
            if (!control.signal.aborted) guardar({ ruta, filas, version });
        }).catch(e => {
            if (!control.signal.aborted) guardar({ ruta, error: e.message, version });
        });
        return () => control.abort();
    }, [ruta, version]);
    return datos.ruta === ruta && datos.version === version ? datos : {};
}

function Navegacion({ pagina, cambiar, ultima }) {
    return <div className="integracion-acciones">
        <button className="boton-outline" disabled={!pagina} onClick={() => cambiar(pagina-1)}>Anterior</button>
        <span>Página {pagina+1}</span>
        <button className="boton-outline" disabled={ultima} onClick={() => cambiar(pagina+1)}>Siguiente</button>
    </div>;
}

function Errores({ carga, revision }) {
    const [pagina, cambiar] = useState(0);
    const { filas, error } = usePagina(base + "/" + carga.id + "/errores?pagina=" + pagina, revision);
    return <div className="detalle-importacion">
        <h3>Incidencias de la carga #{carga.id}</h3>
        {error && <p role="alert">{error}</p>}
        {filas && <><div className="tabla-reportes-scroll"><table className="tabla-reportes">
            <thead><tr><th>Línea CSV</th><th>Tipo</th><th>Motivo</th></tr></thead>
            <tbody>{filas.map(fila => <tr key={fila.linea}><td>{fila.linea}</td><td>{fila.tipo}</td><td>{fila.mensaje}</td></tr>)}</tbody>
        </table></div>
        <Navegacion pagina={pagina} cambiar={cambiar} ultima={(pagina+1)*50 >= carga.duplicadas + carga.rechazadas} /></>}
    </div>;
}

export default function HistorialCargas({ actualizarDirectorio }) {
    const [pagina, cambiar] = useState(0);
    const [revision, renovar] = useState(0);
    const [id, seleccionar] = useState(null);
    const { filas, error } = usePagina(base + "?pagina=" + pagina, revision);
    const actual = filas?.find(c => c.id === id);
    return <section className="panel-blanco integracion-panel">
        <div className="integracion-seguimiento-cabecera">
            <h2>Historial de cargas externas</h2>
            <button className="boton-outline" onClick={() => {
                renovar(n => n+1); actualizarDirectorio();
            }}>Actualizar</button>
        </div>
        {error && <p role="alert">{error}</p>}
        {!filas && !error && <p>Consultando cargas…</p>}
        {filas?.length === 0 && <p>No hay importaciones en esta página.</p>}
        {filas?.length > 0 && <div className="tabla-reportes-scroll">
            <table className="tabla-reportes"><thead><tr>
                {["ID", "Archivo", "Sistema", "Inicio", "Estado", "Total", "Insertadas", "Duplicadas", "Rechazadas", "Detalle"].map(c => <th key={c}>{c}</th>)}
            </tr></thead><tbody>{filas.map(c => <tr key={c.id}>
                <td>{c.id}</td><td>{c.archivo}</td><td>{c.sistema}</td>
                <td>{new Date(c.inicio).toLocaleString("es-EC")}</td><td>{c.estado.replaceAll("_"," ")}</td>
                <td>{c.total}</td><td>{c.insertadas}</td><td>{c.duplicadas}</td><td>{c.rechazadas}</td>
                <td>{c.duplicadas+c.rechazadas > 0 ? <button className="boton-outline"
                    onClick={() => seleccionar(c.id === id ? null : c.id)}>{id === c.id ? "Ocultar" : "Ver errores"}</button> : "Sin errores"}</td>
            </tr>)}</tbody></table>
        </div>}
        <Navegacion pagina={pagina} cambiar={n => { seleccionar(null); cambiar(n); }} ultima={filas?.length !== 20} />
        {actual && <Errores key={id} carga={actual} revision={revision} />}
    </section>;
}
