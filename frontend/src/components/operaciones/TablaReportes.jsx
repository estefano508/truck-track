// Muestra los datos de recorrido y combustible por viaje.
function TablaReportes({ viajes }) {
    if (!viajes.length) return <p className="estado-vacio estado-vacio-grande">Los comparativos estarán disponibles al cerrar un recorrido.</p>;
    return (
        <div className="tabla-reportes-scroll"><table className="tabla-reportes"><thead><tr><th>RECORRIDO</th><th>PREVISTO</th><th>REAL (ODÓMETRO)</th><th>DIFERENCIA</th><th>COMBUSTIBLE</th></tr></thead>
            <tbody>{viajes.map((viaje) => {
                const diferencia = viaje.kilometrajeReal - viaje.distanciaPrevistaKm;
                return <tr key={viaje.id}><td><strong>{viaje.origen} → {viaje.destino}</strong><small>Viaje #{viaje.id} · {viaje.conductorNombre}</small></td>
                    <td>{formatoNumero(viaje.distanciaPrevistaKm)} km</td><td>{formatoNumero(viaje.kilometrajeReal)} km</td>
                    <td><span className={`diferencia-km ${diferencia > 3 ? "diferencia-alerta" : "diferencia-ok"}`}>{diferencia > 0 ? "+" : ""}{formatoNumero(diferencia)} km</span></td>
                    <td>{formatoNumero(viaje.litrosCargados)} L · ${formatoNumero(viaje.gastoCombustible, 2)}</td></tr>;
            })}</tbody></table></div>
    );
}

function formatoNumero(valor, decimales = 1) {
    return new Intl.NumberFormat("es-EC", { maximumFractionDigits: decimales }).format(valor || 0);
}

export default TablaReportes;
