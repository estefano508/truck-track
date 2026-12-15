import { useFormulario } from "../../validacion/useFormulario";
import { conductor } from "../../validacion/esquemas";
import { useWatch } from "react-hook-form";
import Icono from "../Icono";
import { useEffect, useState } from "react";
import { listarConductores } from "../../services/conductorService";
import { esPlacaEcuatoriana, obtenerProvinciaPlaca } from "../../services/validacionesEcuador";

// Esperar a que el usuario termine de escribir y descartar respuestas de consultas anteriores.
function useDisponibilidad(placa, original) {
    const [resultado, fijar] = useState(null);
    const consultar = esPlacaEcuatoriana(placa) && placa !== original;
    useEffect(() => {
        if (!consultar) return;
        let vigente = true;
        const espera = setTimeout(async () => {
            try {
                const { filas } = await listarConductores({ placa });
                if (vigente) fijar({ placa, duplicada: filas.length > 0 });
            } catch {
                // Si falla la consulta previa, el servidor vuelve a verificar al guardar.
                if (vigente) fijar({ placa, sinConexion: true });
            }
        }, 350);
        return () => { vigente = false; clearTimeout(espera); };
    }, [placa, consultar]);
    if (!consultar) return {};
    return resultado?.placa === placa ? resultado : { pendiente: true };
}

function ConductorFormulario({ conductorEditar, onGuardar, onCancelar }) {
    const form = useFormulario(conductor, conductorEditar ?? { placa: "", conductor: "", ruta: "", estado: "" });
    const placa = useWatch({ control: form.control, name: "placa" });
    const provinciaPlaca = obtenerProvinciaPlaca(placa);
    const disponibilidad = useDisponibilidad((placa || "").trim().toUpperCase(), conductorEditar?.placa);
    const impedirEnvio = disponibilidad.duplicada || disponibilidad.pendiente;

    async function guardar(datos) {
        if (impedirEnvio) return;
        if (await onGuardar(datos)) form.reset();
    }

    return (
        <form id="form-conductor" className="tarjeta-formulario" noValidate onSubmit={form.enviar(guardar)}>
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
                            {...form.campo("placa")}
                            {...(disponibilidad.duplicada && !form.formState.errors.placa
                                ? { "aria-invalid": true, "aria-describedby": "placa-duplicada" } : {})}
                            required
                        />
                    </div>
                    {form.aviso("placa") || (disponibilidad.duplicada
                        ? <small id="placa-duplicada" className="error-validacion" role="alert">La placa ya está registrada</small>
                        : <small className="campo-ayuda" role="status">
                            {disponibilidad.pendiente ? "Comprobando placa…" : disponibilidad.sinConexion
                                ? "Se comprobará la placa al guardar." : provinciaPlaca || "La primera letra identifica la provincia."}
                        </small>)}
                </div>

                <div className="campo">
                    <label htmlFor="conductor">Nombre del conductor</label>
                    <div className="campo-con-icono">
                        <Icono nombre="users" size={18} />
                        <input
                            id="conductor"
                            type="text"
                            placeholder="Nombre completo"
                            {...form.campo("conductor")}
                            required
                        />
                    </div>
                    {form.aviso("conductor")}
                </div>

                <div className="campo">
                    <label htmlFor="ruta">Ruta asignada</label>
                    <div className="campo-con-icono">
                        <Icono nombre="route" size={18} />
                        <input
                            id="ruta"
                            type="text"
                            placeholder="Ej. Norte"
                            {...form.campo("ruta")}
                            required
                        />
                    </div>
                    {form.aviso("ruta")}
                </div>

                <div className="campo">
                    <label htmlFor="estado">Estado</label>
                    <select
                        id="estado"
                        {...form.campo("estado")}
                        aria-label="Estado del conductor"
                        required
                    >
                        <option value="" disabled>Selecciona un estado</option>
                        <option value="Activo">Activo</option>
                        <option value="Inactivo">Inactivo</option>
                    </select>
                    {form.aviso("estado")}
                </div>
            </div>

            {form.aviso("root")}
            <div className="formulario-acciones">
                <button className="boton-principal" type="submit" disabled={Boolean(form.bloqueado || impedirEnvio)}>
                    <Icono nombre={conductorEditar ? "check" : "plus"} size={18} />
                    {conductorEditar ? "Guardar cambios" : "Agregar conductor"}
                </button>

                {conductorEditar && (
                    <button className="boton-secundario" type="button" onClick={onCancelar}>
                        <Icono nombre="close" size={17} />
                        Cancelar
                    </button>
                )}
            </div>
        </form>
    );
}

export default ConductorFormulario;
