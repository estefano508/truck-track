import DetalleViaje from "./DetalleViaje";
import Icono from "../Icono";

// Presenta los viajes visibles en formato resumido o ampliado.
function ListaViajes({ viajes, expandido = false, esAdmin, actualizar }) {
    if (!viajes.length) return <p className="estado-vacio">Todavía no hay recorridos. Al iniciar uno aparecerá aquí.</p>;
    return (
        <div className="lista-viajes">
            {viajes.map((viaje) => (
                <article className="viaje-fila" key={viaje.id}>
                    <span className={`viaje-fila-icono ${viaje.estado === "EN_CURSO" ? "viaje-icono-activo" : ""}`}><Icono nombre="route" size={18} /></span>
                    <div className="viaje-fila-contenido">
                        <div className="viaje-fila-cabecera"><strong>{viaje.origen} <span>→</span> {viaje.destino}</strong><em className={viaje.estado === "EN_CURSO" ? "estado-chip-activo" : "estado-chip-listo"}>{viaje.estado === "EN_CURSO" ? "En curso" : "Completado"}</em></div>
                        <p>{viaje.cargaDescripcion}</p>
                        {expandido && <p className="viaje-destinatario">Entrega: {viaje.destinatarioNombre} · {viaje.destinatarioTelefono}</p>}
                        {expandido && <p className="viaje-destinatario">Conductor: {viaje.conductorNombre} · {new Date(viaje.fechaInicio).toLocaleDateString("es-EC")}</p>}
                        <small>{formatoNumero(viaje.distanciaPrevistaKm)} km previstos{viaje.kilometrajeReal != null ? ` · ${formatoNumero(viaje.kilometrajeReal)} km reales` : ""} · {formatoNumero(viaje.litrosCargados)} L</small>
                        {expandido && <DetalleViaje viaje={viaje} esAdmin={esAdmin} actualizar={actualizar} />}
                    </div>
                </article>
            ))}
        </div>
    );
}

function formatoNumero(valor) {
    return new Intl.NumberFormat("es-EC", { maximumFractionDigits: 1 }).format(valor || 0);
}

export default ListaViajes;
