import { useFormulario } from "../../validacion/useFormulario";
import { filtrosFlota } from "../../validacion/esquemas";
import Icono from "../Icono";

function ConductorFiltros({ onBuscar, onLimpiar }) {

    const form = useFormulario(filtrosFlota, { placa: "", ruta: "", estado: "" });
    function limpiarFiltros() {
        form.reset();
        onLimpiar();
    }

    return (
        <form className="filtros tarjeta-filtros" noValidate onSubmit={form.enviar(onBuscar)}>
            <div className="filtros-titulo">
                <span className="filtros-icono"><Icono nombre="search" /></span>
                <div>
                    <h2>Buscar en el directorio</h2>
                    <p>Filtra por placa, ruta o disponibilidad.</p>
                </div>
            </div>

            <div className="campo-filtro">
                <label htmlFor="filtroPlaca">Placa</label>

                <div className="campo-con-icono">
                    <Icono nombre="plate" size={18} />
                    <input
                        id="filtroPlaca"
                        type="text"
                        placeholder="Ej. PBA-1234"
                        {...form.campo("placa")}
                    />
                </div>
                {form.aviso("placa")}
            </div>

            <div className="campo-filtro">
                <label htmlFor="filtroRuta">Ruta</label>

                <div className="campo-con-icono">
                    <Icono nombre="route" size={18} />
                    <input
                        id="filtroRuta"
                        type="text"
                        placeholder="Buscar ruta"
                        {...form.campo("ruta")}
                    />
                </div>
                {form.aviso("ruta")}
            </div>

            <div className="campo-filtro">
                <label htmlFor="filtroEstado">Estado</label>

                <div className="campo-con-icono">
                    <Icono nombre="check" size={18} />
                    <select
                        id="filtroEstado"
                        {...form.campo("estado")}
                    >
                        <option value="">Todos</option>
                        <option value="Activo">Activo</option>
                        <option value="Inactivo">Inactivo</option>
                    </select>
                </div>
                {form.aviso("estado")}
            </div>

            <div className="filtros-acciones">
                <button className="boton-principal" type="submit" disabled={form.bloqueado}>
                    <Icono nombre="search" size={17} />
                    Buscar
                </button>
                <button className="boton-texto" type="button" onClick={limpiarFiltros}>
                    <Icono nombre="reset" size={17} />
                    Limpiar
                </button>
            </div>
        </form>
    );
}

export default ConductorFiltros;
