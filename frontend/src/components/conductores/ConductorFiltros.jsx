
import { useState } from "react";
import Icono from "../Icono";

function ConductorFiltros({ onBuscar, onLimpiar }) {

    const [placa, setPlaca] = useState("");
    const [ruta, setRuta] = useState("");
    const [estado, setEstado] = useState("");

    function manejarBusqueda(evento) {
        evento.preventDefault();

        onBuscar({
            placa: placa.trim(),
            ruta: ruta.trim(),
            estado
        });
    }

    function limpiarFiltros() {
        setPlaca("");
        setRuta("");
        setEstado("");

        onLimpiar();
    }

    return (
        <form className="filtros tarjeta-filtros" onSubmit={manejarBusqueda}>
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
                        value={placa}
                        onChange={(e) => setPlaca(e.target.value)}
                    />
                </div>
            </div>

            <div className="campo-filtro">
                <label htmlFor="filtroRuta">Ruta</label>

                <div className="campo-con-icono">
                    <Icono nombre="route" size={18} />
                    <input
                        id="filtroRuta"
                        type="text"
                        placeholder="Buscar ruta"
                        value={ruta}
                        onChange={(e) => setRuta(e.target.value)}
                    />
                </div>
            </div>

            <div className="campo-filtro">
                <label htmlFor="filtroEstado">Estado</label>

                <div className="campo-con-icono">
                    <Icono nombre="check" size={18} />
                    <select
                        id="filtroEstado"
                        value={estado}
                        onChange={(e) => setEstado(e.target.value)}
                    >
                        <option value="">Todos</option>
                        <option value="Activo">Activo</option>
                        <option value="Inactivo">Inactivo</option>
                    </select>
                </div>
            </div>

            <div className="filtros-acciones">
                <button className="boton-principal" type="submit">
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
