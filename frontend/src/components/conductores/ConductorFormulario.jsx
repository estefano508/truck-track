
import { useEffect, useState } from "react";
import Icono from "../Icono";
import { esPlacaEcuatoriana, obtenerProvinciaPlaca } from "../../services/validacionesEcuador";

function ConductorFormulario({
                                 conductorEditar,
                                 onGuardar,
                                 onCancelar
                             }) {
    const [placa, setPlaca] = useState("");
    const [errorPlaca, setErrorPlaca] = useState("");
    const [conductor, setConductor] = useState("");
    const [ruta, setRuta] = useState("");
    const [estado, setEstado] = useState("");
    const provinciaPlaca = obtenerProvinciaPlaca(placa);

    // Cargar los datos cuando se selecciona un conductor para editar.
    useEffect(() => {
        if (conductorEditar) {
            setPlaca(conductorEditar.placa);
            setErrorPlaca("");
            setConductor(conductorEditar.conductor);
            setRuta(conductorEditar.ruta);
            setEstado(conductorEditar.estado);
        } else {
            limpiarFormulario();
        }
    }, [conductorEditar]);

    function limpiarFormulario() {
        setPlaca("");
        setErrorPlaca("");
        setConductor("");
        setRuta("");
        setEstado("");
    }

    async function manejarEnvio(evento) {
        evento.preventDefault();

        const placaNormalizada = placa.trim().toUpperCase();
        if (!esPlacaEcuatoriana(placaNormalizada)) {
            setErrorPlaca("Ingresa una placa ecuatoriana válida (ej. PBA-1234).");
            return;
        }

        const datos = {
            placa: placaNormalizada,
            conductor: conductor.trim(),
            ruta: ruta.trim(),
            estado
        };

        const guardado = await onGuardar(datos);

        if (guardado) {
            limpiarFormulario();
        }
    }

    function cancelar() {
        limpiarFormulario();
        onCancelar();
    }

    return (
        <form id="form-conductor" className="tarjeta-formulario" onSubmit={manejarEnvio}>
            <div className="tarjeta-cabecera">
                <span className="tarjeta-icono"><Icono nombre={conductorEditar ? "edit" : "plus"} /></span>
                <div>
                    <h2>{conductorEditar ? "Editar conductor" : "Registrar conductor"}</h2>
                    <p>{conductorEditar ? "Actualiza la información del conductor seleccionado." : "Agrega un nuevo integrante a tu flota."}</p>
                </div>
            </div>

            <div className="campos-formulario">
                <div className="campo">
                    <label htmlFor="placa">Placa del vehículo</label>
                    <div className="campo-con-icono">
                        <Icono nombre="plate" size={18} />
                        <input
                            id="placa"
                            type="text"
                            placeholder="Ej. PBA-1234"
                            pattern="[A-Za-z]{3}-[0-9]{3,4}"
                            title="Tres letras, guion y tres o cuatro números"
                            aria-invalid={Boolean(errorPlaca || (placa && !provinciaPlaca))}
                            aria-describedby={errorPlaca ? "placa-error" : "placa-provincia"}
                            value={placa}
                            onChange={(e) => {
                                setPlaca(e.target.value.toUpperCase());
                                setErrorPlaca("");
                            }}
                            required
                        />
                    </div>
                    {errorPlaca
                        ? <small id="placa-error" className="campo-error" role="alert">{errorPlaca}</small>
                        : provinciaPlaca
                            ? <small id="placa-provincia" className="campo-ayuda">Provincia de matriculación: {provinciaPlaca}</small>
                            : placa
                                ? <small id="placa-provincia" className="campo-error" role="alert">La primera letra no corresponde a una provincia ecuatoriana.</small>
                                : <small id="placa-provincia" className="campo-ayuda">La primera letra identifica la provincia.</small>
                    }
                </div>

                <div className="campo">
                    <label htmlFor="conductor">Nombre del conductor</label>
                    <div className="campo-con-icono">
                        <Icono nombre="users" size={18} />
                        <input
                            id="conductor"
                            type="text"
                            placeholder="Nombre completo"
                            value={conductor}
                            onChange={(e) => setConductor(e.target.value)}
                            required
                        />
                    </div>
                </div>

                <div className="campo">
                    <label htmlFor="ruta">Ruta asignada</label>
                    <div className="campo-con-icono">
                        <Icono nombre="route" size={18} />
                        <input
                            id="ruta"
                            type="text"
                            placeholder="Ej. Norte"
                            value={ruta}
                            onChange={(e) => setRuta(e.target.value)}
                            required
                        />
                    </div>
                </div>

                <div className="campo">
                    <label htmlFor="estado">Estado</label>
                    <select
                        id="estado"
                        value={estado}
                        onChange={(e) => setEstado(e.target.value)}
                        aria-label="Estado del conductor"
                        required
                    >
                        <option value="" disabled>Selecciona un estado</option>
                        <option value="Activo">Activo</option>
                        <option value="Inactivo">Inactivo</option>
                    </select>
                </div>
            </div>

            <div className="formulario-acciones">
                <button className="boton-principal" type="submit">
                    <Icono nombre={conductorEditar ? "check" : "plus"} size={18} />
                    {conductorEditar ? "Guardar cambios" : "Agregar conductor"}
                </button>

                {conductorEditar && (
                    <button className="boton-secundario" type="button" onClick={cancelar}>
                        <Icono nombre="close" size={17} />
                        Cancelar
                    </button>
                )}
            </div>
        </form>
    );
}

export default ConductorFormulario;
