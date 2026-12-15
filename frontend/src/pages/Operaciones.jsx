import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import BotonCerrarSesion from "../components/BotonCerrarSesion";
import Icono from "../components/Icono";
import MarcaFlota from "../components/MarcaFlota";
import ListaViajes from "../components/operaciones/ListaViajes";
import MapaRuta from "../components/operaciones/MapaRuta";
import PanelRecorrido from "../components/operaciones/PanelRecorrido";
import TablaReportes from "../components/operaciones/TablaReportes";
import { obtenerUsuarioActual } from "../services/authService";
import {
    crearViaje,
    finalizarViaje,
    listarNotificaciones,
    listarViajes,
    registrarAlertaRuta,
    registrarCargaCombustible
} from "../services/viajeService";
import "../styles/operaciones.css";

const TABS = [
    { id: "resumen", label: "Resumen", icon: "car" },
    { id: "viajes", label: "Viajes", icon: "route" },
    { id: "reportes", label: "Reportes", icon: "check" },
    { id: "alertas", label: "Alertas", icon: "pause" }
];
const ANIO_ACTUAL = new Date().getFullYear();

function formatoNumero(valor, decimales = 1) {
    return new Intl.NumberFormat("es-EC", { maximumFractionDigits: decimales }).format(valor || 0);
}

function Operaciones() {
    const navigate = useNavigate();
    const [usuario, setUsuario] = useState(null);
    const [viajes, setViajes] = useState([]);
    const [alertas, setAlertas] = useState([]);
    const [tab, setTab] = useState("resumen");
    const [cargando, setCargando] = useState(true);
    const [procesando, setProcesando] = useState(false);
    const [aviso, setAviso] = useState(null);
    const [solicitudRuta, setSolicitudRuta] = useState(null);
    const [rutaCalculada, setRutaCalculada] = useState(null);
    const [googleMaps, setGoogleMaps] = useState(null);
    const [rutaCalculando, setRutaCalculando] = useState(false);
    const [llegadaEstimada, setLlegadaEstimada] = useState(null);
    const solicitudRutaActualRef = useRef(null);
    // Deriva el rol y los indicadores a partir del estado de operaciones.
    const esAdmin = usuario?.rol?.toUpperCase() === "ADMIN";
    const viajeActivo = viajes.find((viaje) => viaje.estado === "EN_CURSO");
    const cantidadDesvios = alertas.filter((alerta) => alerta.mensaje.toLowerCase().includes("fuera de la ruta")).length;
    const viajesTerminados = viajes.filter((viaje) => viaje.estado === "COMPLETADO");
    const kilometrosReales = viajesTerminados.reduce((total, viaje) => total + (viaje.kilometrajeReal || 0), 0);
    const consumoTotal = viajes.reduce((total, viaje) => total + viaje.litrosCargados, 0);
    const gastoTotal = viajes.reduce((total, viaje) => total + viaje.gastoCombustible, 0);

    const mostrarAviso = useCallback((mensaje, tipo = "ok") => {
        setAviso({ mensaje, tipo });
    }, []);

    const actualizarDatos = useCallback(async () => {
        const [listaViajes, listaAlertas] = await Promise.all([listarViajes(), listarNotificaciones()]);
        setViajes(listaViajes);
        setAlertas(listaAlertas);
        return listaViajes;
    }, []);

    // Recupera la sesión y reconstruye la ruta si hay un viaje activo.
    useEffect(() => {
        let vigente = true;
        async function cargar() {
            try {
                const actual = await obtenerUsuarioActual();
                if (!vigente) return;
                setUsuario(actual);
                const [listaViajes, listaAlertas] = await Promise.all([listarViajes(), listarNotificaciones()]);
                if (!vigente) return;
                setViajes(listaViajes);
                setAlertas(listaAlertas);
                const activo = listaViajes.find((viaje) => viaje.estado === "EN_CURSO");
                if (activo) {
                    const solicitud = { origen: activo.origen, destino: activo.destino, id: activo.id, nonce: `viaje-${activo.id}` };
                    solicitudRutaActualRef.current = solicitud.nonce;
                    setSolicitudRuta(solicitud);
                }
            } catch (error) {
                if (vigente) {
                    if (error.message.includes("sesión") || error.message.includes("401")) {
                        navigate("/login", { replace: true });
                    } else {
                        mostrarAviso(error.message, "error");
                    }
                }
            } finally {
                if (vigente) setCargando(false);
            }
        }
        cargar();
        return () => { vigente = false; };
    }, [navigate, mostrarAviso]);

    const manejarRutaCalculada = useCallback((ruta) => {
        setRutaCalculada(ruta);
        if (viajeActivo && ruta) {
            setLlegadaEstimada(new Date(Date.now() + ruta.duracion * 1000));
        }
    }, [viajeActivo]);

    const finalizarCalculoRuta = useCallback((idSolicitud) => {
        if (solicitudRutaActualRef.current === idSolicitud) {
            setRutaCalculando(false);
        }
    }, []);

    // Registra la desviación reportada por el mapa en el viaje activo.
    const reportarDesviacion = useCallback(async (punto) => {
        if (!viajeActivo) return;
        try {
            await registrarAlertaRuta(viajeActivo.id, {
                mensaje: "El conductor se encuentra fuera de la ruta planificada.",
                ...punto
            });
            const nuevasAlertas = await listarNotificaciones();
            setAlertas(nuevasAlertas);
            mostrarAviso("Desvío detectado y notificado al administrador.", "alerta");
        } catch (error) {
            mostrarAviso(`No se pudo enviar la alerta de desvío: ${error.message}`, "error");
        }
    }, [viajeActivo, mostrarAviso]);

    const calcularRuta = useCallback(async (origen, destino) => {
        if (!origen.trim() || !destino.trim()) {
            mostrarAviso("Completa el punto de partida y el destino.", "error");
            return false;
        }
        if (!googleMaps) {
            mostrarAviso("Google Maps todavía no está listo. Espera a que cargue el mapa e inténtalo de nuevo.", "error");
            return false;
        }
        const nonce = `ruta-${Date.now()}`;
        solicitudRutaActualRef.current = nonce;
        setRutaCalculando(true);
        setRutaCalculada(null);
        setSolicitudRuta({ origen: origen.trim(), destino: destino.trim(), nonce });
        return true;
    }, [googleMaps, mostrarAviso]);

    // Actualiza el panel y vincula el mapa al viaje recién iniciado.
    const iniciarViaje = useCallback(async (datos) => {
        setProcesando(true);
        try {
            const nuevo = await crearViaje(datos);
            if (rutaCalculada) {
                setLlegadaEstimada(new Date(Date.now() + rutaCalculada.duracion * 1000));
            }
            await actualizarDatos();
            const solicitud = { origen: nuevo.origen, destino: nuevo.destino, id: nuevo.id, nonce: `viaje-${nuevo.id}` };
            solicitudRutaActualRef.current = solicitud.nonce;
            setSolicitudRuta(solicitud);
            setRutaCalculada(null);
            mostrarAviso("Recorrido y envío registrados. Seguimiento activado.");
            return true;
        } finally {
            setProcesando(false);
        }
    }, [actualizarDatos, mostrarAviso, rutaCalculada]);

    const guardarCombustible = useCallback(async (id, datos) => {
        setProcesando(true);
        try {
            await registrarCargaCombustible(id, datos);
            await actualizarDatos();
            mostrarAviso("Carga de gasolina y factura guardadas.");
            return true;
        } finally {
            setProcesando(false);
        }
    }, [actualizarDatos, mostrarAviso]);

    // Persiste el cierre y actualiza los indicadores.
    const terminarViaje = useCallback(async (id, datos) => {
        setProcesando(true);
        try {
            await finalizarViaje(id, datos);
            await actualizarDatos();
            setSolicitudRuta(null);
            mostrarAviso("Viaje finalizado. El reporte comparativo está disponible.");
            return true;
        } finally {
            setProcesando(false);
        }
    }, [actualizarDatos, mostrarAviso]);

    if (cargando) {
        return <main className="operaciones-cargando"><span className="spinner" /> Preparando tu espacio de trabajo…</main>;
    }

    return (
        <main className="operaciones-app">
            <aside className="operaciones-sidebar">
                <MarcaFlota />
                <div className="sidebar-separador" />
                <p className="sidebar-titulo">ESPACIO DE TRABAJO</p>
                <nav aria-label="Navegación principal">
                    {TABS.map((item) => (
                        <button
                            className={`sidebar-enlace${tab === item.id ? " sidebar-enlace-activo" : ""}`}
                            type="button"
                            key={item.id}
                            onClick={() => setTab(item.id)}
                        >
                            <Icono nombre={item.icon} size={18} />
                            {item.label}
                            {item.id === "alertas" && alertas.length > 0 && <span className="sidebar-contador">{alertas.length}</span>}
                        </button>
                    ))}
                    {esAdmin && <Link className="sidebar-enlace" to="/conductores"><Icono nombre="users" size={18} /> Conductores</Link>}
                    {esAdmin && <Link className="sidebar-enlace" to="/conductores/soap"><Icono nombre="users" size={18} /> Integración SOAP</Link>}
                </nav>
                <div className="sidebar-pie">
                    <span className="sidebar-avatar">{usuario?.nombre?.charAt(0)?.toUpperCase() || "U"}</span>
                    <span><strong>{usuario?.nombre}</strong><small>{esAdmin ? "Administrador" : "Conductor"}</small></span>
                </div>
            </aside>

            <div className="operaciones-principal">
                <header className="operaciones-header">
                    <div className="breadcrumbs"><span>Inicio</span><b>/</b><strong>{TABS.find((item) => item.id === tab)?.label}</strong></div>
                    <div className="header-usuario">
                        <span className="header-rol">{esAdmin ? "ADMINISTRADOR" : "CONDUCTOR"}</span>
                        <span className="header-avatar">{usuario?.nombre?.charAt(0)?.toUpperCase() || "U"}</span>
                        <BotonCerrarSesion />
                    </div>
                </header>

                <div className="operaciones-contenido">
                    {aviso && (
                        <div className={`operaciones-aviso aviso-${aviso.tipo}`} role="status">
                            <span>{aviso.tipo === "error" ? "!" : aviso.tipo === "alerta" ? "⌖" : "✓"}</span>
                            {aviso.mensaje}
                            <button type="button" aria-label="Cerrar aviso" onClick={() => setAviso(null)}>×</button>
                        </div>
                    )}

                    <section className="operaciones-hero">
                        <div>
                            <span className="hero-etiqueta"><i /> {esAdmin ? "CENTRO DE CONTROL" : "PANEL DEL CONDUCTOR"}</span>
                            <h1>{tab === "resumen" ? `Buen día, ${usuario?.nombre?.split(" ")[0] || "equipo"}` : TABS.find((item) => item.id === tab)?.label}</h1>
                            <p>{esAdmin ? "Supervisa cada recorrido, entrega y alerta de tu flota." : "Planifica tu ruta, registra tu envío y mantén cada viaje bajo control."}</p>
                        </div>
                        <div className="hero-insignia" aria-hidden="true"><Icono nombre="route" size={45} /></div>
                    </section>

                    {tab !== "alertas" && (
                        <section className="operaciones-kpis" aria-label="Resumen de operación">
                            <article><span className="kpi-icono kpi-viajes"><Icono nombre="route" /></span><div><small>Viajes registrados</small><strong>{viajes.length}</strong><em>{viajeActivo ? "1 recorrido en curso" : "Todos los recorridos"}</em></div></article>
                            <article><span className="kpi-icono kpi-km"><Icono nombre="car" /></span><div><small>Kilómetros reales</small><strong>{formatoNumero(kilometrosReales)} <i>km</i></strong><em>En {viajesTerminados.length} viajes completados</em></div></article>
                            <article><span className="kpi-icono kpi-gas">⛽</span><div><small>Combustible cargado</small><strong>{formatoNumero(consumoTotal)} <i>L</i></strong><em>${formatoNumero(gastoTotal, 2)} registrados</em></div></article>
                            <article><span className="kpi-icono kpi-alerta">⌖</span><div><small>Desvíos detectados</small><strong>{cantidadDesvios}</strong><em>{esAdmin ? "En todos los recorridos" : "En tus recorridos"}</em></div></article>
                        </section>
                    )}

                    {(tab === "resumen" || tab === "viajes") && (
                        <>
                            <div className="operaciones-grid">
                                <div className="operaciones-columna">
                                    <PanelRecorrido
                                        esAdmin={esAdmin}
                                        viajeActivo={viajeActivo}
                                        rutaCalculada={rutaCalculada}
                                        googleMaps={googleMaps}
                                        rutaCalculando={rutaCalculando}
                                        llegadaEstimada={llegadaEstimada}
                                        procesando={procesando}
                                        onCalcularRuta={calcularRuta}
                                        onIniciar={iniciarViaje}
                                        onCombustible={guardarCombustible}
                                        onFinalizar={terminarViaje}
                                    />
                                    <section className="panel-blanco tarjeta-historial">
                                        <div className="panel-titulo"><div><h2>Actividad reciente</h2><p>Rutas y envíos de {esAdmin ? "tu flota" : "tu cuenta"}.</p></div><button className="boton-texto" type="button" onClick={() => setTab("viajes")}>Ver todo →</button></div>
                                        <ListaViajes viajes={viajes.slice(0, 4)} />
                                    </section>
                                </div>
                                <div className="operaciones-columna">
                                    <MapaRuta
                                        solicitudRuta={solicitudRuta}
                                        seguimientoActivo={!esAdmin && Boolean(viajeActivo)}
                                        onRutaCalculada={manejarRutaCalculada}
                                        onRutaFinalizada={finalizarCalculoRuta}
                                        onMapsLoaded={setGoogleMaps}
                                        onDesviacion={reportarDesviacion}
                                        onAviso={mostrarAviso}
                                    />
                                    <section className="panel-blanco panel-notificaciones">
                                        <div className="panel-titulo"><div><h2>Notificaciones</h2><p>Actividad y alertas de ruta.</p></div><button className="boton-texto" type="button" onClick={() => setTab("alertas")}>Ver todas →</button></div>
                                        {alertas.slice(0, 3).length ? alertas.slice(0, 3).map((alerta) => (
                                            <div className="notificacion-item" key={alerta.id}><span className="notificacion-pin"><Icono nombre="warning" size={16} /></span><div><strong>{alerta.mensaje}</strong><small>Viaje #{alerta.viajeId} · {new Date(alerta.fecha).toLocaleString("es-EC")}</small></div></div>
                                        )) : <p className="estado-vacio">No hay notificaciones por ahora.</p>}
                                    </section>
                                </div>
                            </div>
                        </>
                    )}

                    {(tab === "viajes" || tab === "reportes") && (
                        <section className="panel-blanco panel-listado-viajes">
                            <div className="panel-titulo"><div><h2>{tab === "reportes" ? "Comparativo de kilometraje" : "Historial de recorridos"}</h2><p>{tab === "reportes" ? "Distancia calculada frente al kilometraje registrado al finalizar." : "Detalle de los recorridos y envíos registrados."}</p></div></div>
                            {tab === "reportes" ? <TablaReportes viajes={viajesTerminados} /> : <ListaViajes viajes={viajes} expandido esAdmin={esAdmin}
                                actualizar={async (eliminado) => {
                                    if (eliminado) {
                                        solicitudRutaActualRef.current = null;
                                        setSolicitudRuta(null);
                                        setRutaCalculada(null);
                                        setLlegadaEstimada(null);
                                    }
                                    await actualizarDatos();
                                }} />}
                        </section>
                    )}

                    {tab === "alertas" && (
                        <section className="panel-blanco panel-listado-viajes">
                            <div className="panel-titulo"><div><h2>Alertas y notificaciones</h2><p>{esAdmin ? "Eventos de todos los conductores y recorridos." : "Eventos relacionados con tus recorridos."}</p></div><span className="badge-alerta">{alertas.length} eventos</span></div>
                            {alertas.length ? (
                                <div className="lista-alertas">
                                    {alertas.map((alerta) => (
                                        <article className="alerta-fila" key={alerta.id}>
                                            <span className="alerta-fila-icono"><Icono nombre="warning" size={19} /></span>
                                            <div><strong>{alerta.mensaje}</strong><p>Viaje #{alerta.viajeId}{esAdmin ? ` · Conductor: ${alerta.conductorUsername}` : ""}</p><small>{new Date(alerta.fecha).toLocaleString("es-EC")}{alerta.latitud != null && alerta.longitud != null ? ` · ${formatoNumero(alerta.latitud, 5)}, ${formatoNumero(alerta.longitud, 5)}` : ""}</small></div>
                                            {esAdmin && <span className="alerta-admin-tag">FLOTA</span>}
                                        </article>
                                    ))}
                                </div>
                            ) : <p className="estado-vacio estado-vacio-grande">No hay alertas registradas. Te avisaremos si un conductor se desvía.</p>}
                        </section>
                    )}
                </div>
                <footer className="operaciones-footer"><span>© {ANIO_ACTUAL} Ruta+ · Gestión inteligente de flota</span><span>Soporte administrativo: <a href="mailto:admin@flotataxis.local">admin@flotataxis.local</a></span></footer>
            </div>
        </main>
    );
}

export default Operaciones;
