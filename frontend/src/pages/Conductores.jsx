
import { useEffect, useState } from "react";
import { Link } from "react-router-dom";

import ConductorFormulario from "../components/conductores/ConductorFormulario";
import ConductorTabla from "../components/conductores/ConductorTabla";
import ConductorFiltros from "../components/conductores/ConductorFiltros";
import MarcaFlota from "../components/MarcaFlota";
import Icono from "../components/Icono";
import BotonCerrarSesion from "../components/BotonCerrarSesion";
import "../styles/operaciones.css";

import {
    listarConductores,
    registrarConductor,
    actualizarConductor,
    obtenerConductor,
    eliminarConductor
} from "../services/conductorService";

const ANIO_ACTUAL = new Date().getFullYear();

function Conductores() {

    const [conductores, setConductores] = useState([]);
    const [conductorEditar, setConductorEditar] = useState(null);
    const [mensaje, setMensaje] = useState("");
    const [cargando, setCargando] = useState(true);
    const activos = conductores.filter((item) => item.estado === "Activo").length;
    const inactivos = conductores.length - activos;

    // Los filtros se conservan mientras se avanza por las páginas del servidor.
    const [consulta, setConsulta] = useState({ filtros: {}, pagina: 0, total: 0 });
    async function cargarConductores(filtros = {}, pagina = 0) {
        try {
            setCargando(true);

            const resultado = await listarConductores(filtros, pagina);

            setConductores(resultado.filas);
            setConsulta({ filtros, pagina, total: resultado.total });
        } catch (error) {
            setMensaje("Error al consultar: " + error.message);
        } finally {
            setCargando(false);
        }
    }

    // Consultar automáticamente al abrir la página.
    useEffect(() => {
        let vigente = true;
        listarConductores().then(({ filas, total }) => {
            if (!vigente) return;
            setConductores(filas);
            setConsulta({ filtros: {}, pagina: 0, total });
        }).catch(e => { if (vigente) setMensaje(e.message); })
          .finally(() => { if (vigente) setCargando(false); });
        return () => { vigente = false; };
    }, []);

    // Registrar o actualizar.
    async function guardarConductor(datos) {
        if (conductorEditar) {
            await actualizarConductor(conductorEditar.id, datos);
            setMensaje("Conductor actualizado correctamente.");
            setConductorEditar(null);
        } else {
            await registrarConductor(datos);
            setMensaje("Conductor registrado correctamente.");
        }

        await cargarConductores();

        return true;
    }

    // Preparar formulario para editar.
    async function editarConductor(id) {
        try {
            const resultado = await obtenerConductor(id);

            setConductorEditar(resultado);
            setMensaje("Editando conductor #" + id);
            document.getElementById("form-conductor")?.scrollIntoView({
                behavior: "smooth",
                block: "center"
            });

        } catch (error) {
            setMensaje("Error al obtener conductor: " + error.message);
        }
    }

    // Eliminar conductor.
    async function borrarConductor(id) {
        const confirmar = window.confirm(
            "¿Estás seguro de eliminar este conductor?"
        );

        if (!confirmar) return;

        try {
            await eliminarConductor(id);

            setMensaje("Conductor eliminado correctamente.");

            if (conductorEditar?.id === id) {
                setConductorEditar(null);
            }

            await cargarConductores();

        } catch (error) {
            setMensaje("No se pudo eliminar: " + error.message);
        }
    }

    // Buscar mediante filtros.
    function buscarConductores(filtros) {
        cargarConductores(filtros);
    }

    // Limpiar filtros.
    function limpiarBusqueda() {
        cargarConductores();
    }

    return (
        <main className="operaciones-app">
            <aside className="operaciones-sidebar conductores-sidebar">
                <MarcaFlota />
                <div className="sidebar-separador" />
                <p className="sidebar-titulo">ESPACIO DE TRABAJO</p>
                <nav aria-label="Navegación principal">
                    <Link className="sidebar-enlace" to="/operaciones">
                        <Icono nombre="route" size={18} />
                        Operaciones
                    </Link>
                    <Link className="sidebar-enlace sidebar-enlace-activo" to="/conductores" aria-current="page">
                        <Icono nombre="users" size={18} />
                        Conductores
                    </Link>
                    <Link className="sidebar-enlace" to="/conductores/soap">
                        <Icono nombre="users" size={18} />
                        Integración SOAP
                    </Link>
                </nav>
                <div className="sidebar-pie">
                    <span className="sidebar-avatar">A</span>
                    <span><strong>Administrador</strong><small>Gestión de flota</small></span>
                </div>
            </aside>

            <div className="operaciones-principal">
                <header className="operaciones-header">
                    <div className="breadcrumbs"><span>Inicio</span><b>/</b><strong>Conductores</strong></div>
                    <div className="header-usuario">
                        <span className="header-rol">ADMINISTRADOR</span>
                        <span className="header-avatar">A</span>
                        <BotonCerrarSesion />
                    </div>
                </header>

                <div className="operaciones-contenido conductores-contenido">
                    <section className="operaciones-hero">
                        <div>
                            <span className="hero-etiqueta"><i /> CENTRO DE CONTROL</span>
                            <h1>Conductores</h1>
                            <p>Administra el equipo, las rutas asignadas y la disponibilidad de tu flota.</p>
                        </div>
                        <div className="hero-insignia" aria-hidden="true"><Icono nombre="users" size={45} /></div>
                    </section>

                    <section className="operaciones-kpis conductores-kpis" aria-label="Resumen de conductores">
                        <article>
                            <span className="kpi-icono kpi-viajes"><Icono nombre="users" /></span>
                            <div><small>Conductores en vista</small><strong>{conductores.length}</strong><em>Resultados</em></div>
                        </article>
                        <article>
                            <span className="kpi-icono kpi-km"><Icono nombre="check" /></span>
                            <div><small>Activos en vista</small><strong>{activos}</strong><em>Disponibles</em></div>
                        </article>
                        <article>
                            <span className="kpi-icono kpi-gas"><Icono nombre="pause" /></span>
                            <div><small>Inactivos en vista</small><strong>{inactivos}</strong><em>En pausa</em></div>
                        </article>
                    </section>

                    {mensaje && (
                        <div
                            id="mensajeConsulta"
                            className={`aviso operaciones-aviso${mensaje.startsWith("Error") || mensaje.startsWith("No se pudo") ? " aviso-error" : ""}`}
                            role="status"
                        >
                            <span className="aviso-punto" />
                            {mensaje}
                            <button className="aviso-cerrar" type="button" aria-label="Cerrar mensaje" onClick={() => setMensaje("")}>
                                <Icono nombre="close" size={17} />
                            </button>
                        </div>
                    )}

                    <div className="seccion-titulo">
                        <div>
                            <p className="sobre-titulo">GESTIÓN DIARIA</p>
                            <h2>Administración de conductores</h2>
                        </div>
                        <span className="actualizado-chip"><i /> Datos en tiempo real</span>
                    </div>

                    <ConductorFormulario key={conductorEditar?.id ?? "nuevo"}
                        conductorEditar={conductorEditar}
                        onGuardar={guardarConductor}
                        onCancelar={() => setConductorEditar(null)}
                    />

                    <ConductorFiltros
                        onBuscar={buscarConductores}
                        onLimpiar={limpiarBusqueda}
                    />

                    <section className="seccion-lista">
                        <div className="lista-encabezado">
                            <div>
                                <h2>Directorio de conductores</h2>
                                <p>Consulta y administra los conductores de tu flota.</p>
                            </div>
                            <span className="contador-resultados">{consulta.total} {consulta.total === 1 ? "registro" : "registros"}</span>
                        </div>

                        {cargando ? (
                            <div className="estado-cargando"><span className="spinner" /> Consultando conductores...</div>
                        ) : (
                            <ConductorTabla
                                conductores={conductores}
                                onEditar={editarConductor}
                                onEliminar={borrarConductor}
                            />
                        )}
                        {consulta.total > 20 && <nav className="lista-encabezado" aria-label="Páginas del directorio">
                            <button className="boton-outline" disabled={cargando || !consulta.pagina}
                                onClick={() => cargarConductores(consulta.filtros, consulta.pagina - 1)}>Anterior</button>
                            <span>Página {consulta.pagina + 1} de {Math.ceil(consulta.total / 20)}</span>
                            <button className="boton-outline" disabled={cargando || (consulta.pagina + 1) * 20 >= consulta.total}
                                onClick={() => cargarConductores(consulta.filtros, consulta.pagina + 1)}>Siguiente</button>
                        </nav>}
                    </section>
                </div>
                <footer className="operaciones-footer">
                    <span>© {ANIO_ACTUAL} Ruta+ · Gestión inteligente de flota</span>
                    <span>Soporte administrativo: <a href="mailto:admin@flotataxis.local">admin@flotataxis.local</a></span>
                </footer>
            </div>
        </main>
    );
}

export default Conductores;
