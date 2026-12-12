
import Icono from "../Icono";

function ConductorTabla({
                            conductores,
                            onEditar,
                            onEliminar
                        }) {
    return (
        <div className="tabla-contenedor">
            <table className="tabla-conductores">
                <thead>
                <tr>
                    <th>CONDUCTOR</th>
                    <th>VEHÍCULO</th>
                    <th>RUTA ASIGNADA</th>
                    <th>ESTADO</th>
                    <th className="columna-acciones">ACCIONES</th>
                </tr>
                </thead>

                <tbody>
                {conductores.length === 0 ? (
                    <tr>
                        <td className="tabla-vacia" colSpan="5">
                            <span className="vacio-icono"><Icono nombre="users" size={27} /></span>
                            <strong>No encontramos conductores</strong>
                            <span>Prueba cambiando los filtros o registra un nuevo conductor.</span>
                        </td>
                    </tr>
                ) : (
                    conductores.map((taxi) => (
                        <tr key={taxi.id}>
                            <td data-label="Conductor">
                                <div className="conductor-identidad">
                                    <span className="conductor-avatar">{taxi.conductor?.charAt(0)?.toUpperCase() || "C"}</span>
                                    <span><strong>{taxi.conductor}</strong><small>Conductor #{taxi.id}</small></span>
                                </div>
                            </td>
                            <td data-label="Vehículo">
                                <span className="placa-chip">{taxi.placa}</span>
                            </td>
                            <td data-label="Ruta">
                                <span className="ruta-celda"><Icono nombre="route" size={16} />{taxi.ruta}</span>
                            </td>
                            <td data-label="Estado">
                                <span className={`estado-pill ${taxi.estado === "Activo" ? "estado-activo" : "estado-inactivo"}`}>
                                    <i />{taxi.estado}
                                </span>
                            </td>
                            <td className="acciones-celda" data-label="Acciones">
                                <button
                                    className="boton-icono boton-editar"
                                    type="button"
                                    onClick={() => onEditar(taxi.id)}
                                    aria-label={`Editar a ${taxi.conductor}`}
                                    title="Editar conductor"
                                >
                                    <Icono nombre="edit" size={17} />
                                </button>

                                <button
                                    className="boton-icono boton-eliminar"
                                    type="button"
                                    onClick={() => onEliminar(taxi.id)}
                                    aria-label={`Eliminar a ${taxi.conductor}`}
                                    title="Eliminar conductor"
                                >
                                    <Icono nombre="trash" size={17} />
                                </button>
                            </td>
                        </tr>
                    ))
                )}
                </tbody>
            </table>
        </div>
    );
}

export default ConductorTabla;
