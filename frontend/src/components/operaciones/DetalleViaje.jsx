import { useFormulario } from "../../validacion/useFormulario";
import { entrega, combustible } from "../../validacion/esquemas";
import { useEffect, useState } from "react";
import { leerAdjunto } from "../../services/archivoService";
import { editarEntrega, eliminarViaje, listarCargas, editarCarga, eliminarCarga,
    registrarCargaCombustible } from "../../services/viajeService";

const campos = [
    ["cargaDescripcion", "Carga", 500],
    ["destinatarioNombre", "Destinatario", 120],
    ["destinatarioTelefono", "Teléfono", 40]
];

export default function DetalleViaje({ viaje, esAdmin, actualizar }) {
    const [abierto, abrir] = useState(false);
    const [filas, setFilas] = useState(null);
    const [edicion, editar] = useState(null);
    const [ocupado, bloquear] = useState(false);
    const [error, avisar] = useState("");
    const [revision, recargar] = useState(0);
    const editable = !esAdmin && viaje.estado === "EN_CURSO";
    const id = viaje.id;

    // Consultar bajo demanda evita una petición por cada viaje del historial.
    useEffect(() => {
        if (!abierto) return;
        let vigente = true;
        listarCargas(id).then(datos => { if (vigente) setFilas(datos); })
            .catch(e => { if (vigente) avisar(e.message); });
        return () => { vigente = false; };
    }, [abierto, id, viaje.litrosCargados, viaje.gastoCombustible, revision]);

    async function ejecutar(accion, eliminado = false) {
        bloquear(true);
        avisar("");
        try {
            await accion();
            editar(null);
            if (!eliminado) recargar(n => n + 1);
            await actualizar(eliminado);
        } catch (e) {
            if (edicion) throw e;
            avisar(e.message);
        } finally {
            bloquear(false);
        }
    }

    async function guardar(datos) {
        await ejecutar(async () => {
            if (edicion.entrega) return editarEntrega(id, datos);
            const carga = { ...datos, factura: await leerAdjunto(datos.factura) };
            return edicion.id ? editarCarga(id, edicion.id, carga) : registrarCargaCombustible(id, carga);
        });
    }

    return <div className="detalle-viaje">
        <button type="button" aria-expanded={abierto} disabled={ocupado} onClick={() => {
            setFilas(null); abrir(!abierto); editar(null); avisar("");
        }}>{abierto ? "Ocultar detalle" : "Ver entrega y combustible"}</button>
        {abierto && <section aria-label={"Detalle del viaje " + id}>
            <strong>Combustible · {viaje.litrosCargados} L · USD {viaje.gastoCombustible.toFixed(2)}</strong>
            {!filas && !error && <p>Consultando cargas…</p>}
            {filas?.length === 0 && <p>Sin cargas registradas.</p>}
            {filas?.map(fila => <div key={fila.id} className="detalle-linea">
                <span>{new Date(fila.fecha).toLocaleDateString("es-EC")} · {fila.litros} L · USD {fila.precio.toFixed(2)}
                    {fila.conFactura && " · Factura adjunta"}</span>
                {editable && !edicion && <>
                    <button disabled={ocupado} onClick={() => editar(fila)}>Editar carga</button>
                    <button className="quitar" disabled={ocupado} onClick={() => {
                        if (window.confirm("¿Eliminar esta carga y su factura?")) ejecutar(() => eliminarCarga(id, fila.id));
                    }}>Eliminar carga</button>
                </>}
            </div>)}
            {editable && !edicion && <div className="detalle-linea">
                <button disabled={ocupado} onClick={() => editar({})}>Agregar combustible</button>
                <button disabled={ocupado} onClick={() => editar({ entrega: true })}>Editar entrega</button>
                <button className="quitar" disabled={ocupado || !filas || filas.length > 0} onClick={() => {
                    if (window.confirm("¿Eliminar el viaje en curso y sus notificaciones?")) ejecutar(() => eliminarViaje(id), true);
                }}>Eliminar viaje</button>
            </div>}
            {editable && edicion && <Editor viaje={viaje} edicion={edicion} ocupado={ocupado}
                guardar={guardar} cancelar={() => { editar(null); avisar(""); }} />}
            {error && <p role="alert">{error}</p>}
        </section>}
    </div>;
}

// Cada apertura monta una instancia nueva y evita arrastrar errores entre dos facturas.
function Editor({ viaje, edicion, ocupado, guardar, cancelar }) {
    const form = useFormulario(edicion.entrega ? entrega : combustible, edicion.entrega
        ? Object.fromEntries(campos.map(([nombre]) => [nombre, viaje[nombre]]))
        : { litros: String(edicion.litros ?? ""), precio: String(edicion.precio ?? "") });
    return <form noValidate onSubmit={form.enviar(guardar)}>
                {edicion.entrega ? campos.map(([nombre, etiqueta, max]) =>
                    <label key={nombre} className="campo-operacion">{etiqueta}
                        <input {...form.campo(nombre)} required pattern=".*[^ ].*" maxLength={max} />{form.aviso(nombre)}
                    </label>) : <>
                    <label className="campo-operacion">Litros<input {...form.campo("litros")} type="number" min="0.01" max="99999999.99" step="0.01" required />{form.aviso("litros")}</label>
                    <label className="campo-operacion">Total (USD)<input {...form.campo("precio")} type="number" min="0.01" max="99999999.99" step="0.01" required />{form.aviso("precio")}</label>
                    <label className="campo-operacion">{edicion.conFactura ? "Reemplazar factura (opcional)" : "Factura (opcional)"}
                        <input {...form.campo("factura")} type="file" accept="image/jpeg,image/png,image/webp,application/pdf" />{form.aviso("factura")}</label>
                </>}
                {form.aviso("root")}
                <div className="detalle-linea">
                    <button type="submit" disabled={ocupado || form.bloqueado}>Guardar</button>
                    <button type="button" disabled={ocupado} onClick={cancelar}>Cancelar</button>
                </div>
            </form>;
}
