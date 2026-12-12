import { useEffect, useRef, useState } from "react";
import Icono from "../Icono";
import { leerAdjunto } from "../../services/archivoService";

// Reúne las acciones de planificación y seguimiento del viaje.
function PanelRecorrido({
    esAdmin,
    viajeActivo,
    rutaCalculada,
    googleMaps,
    rutaCalculando,
    llegadaEstimada,
    procesando,
    onCalcularRuta,
    onIniciar,
    onCombustible,
    onFinalizar
}) {
    const formularioInicioRef = useRef(null);
    const formularioCombustibleRef = useRef(null);
    const formularioFinalRef = useRef(null);
    const [origen, setOrigen] = useState("");
    const [destino, setDestino] = useState("");
    const [origenCalculado, setOrigenCalculado] = useState("");
    const [destinoCalculado, setDestinoCalculado] = useState("");
    const [rendimientoLitros, setRendimientoLitros] = useState("9");
    const [kilometrajeInicio, setKilometrajeInicio] = useState("");
    const [fotoInicio, setFotoInicio] = useState(null);
    const [descripcionCarga, setDescripcionCarga] = useState("");
    const [destinatario, setDestinatario] = useState("");
    const [telefonoDestinatario, setTelefonoDestinatario] = useState("");
    const [kilometrajeFinal, setKilometrajeFinal] = useState("");
    const [fotoFinal, setFotoFinal] = useState(null);
    const [litros, setLitros] = useState("");
    const [precio, setPrecio] = useState("");
    const [factura, setFactura] = useState(null);
    const rutaValida = Boolean(rutaCalculada)
        && origenCalculado === origen.trim()
        && destinoCalculado === destino.trim();

    async function solicitarRuta(evento) {
        evento.preventDefault();
        const solicitada = await onCalcularRuta(origen, destino);
        if (solicitada) {
            setOrigenCalculado(origen.trim());
            setDestinoCalculado(destino.trim());
        }
    }

    async function iniciarViaje(evento) {
        evento.preventDefault();
        if (!rutaValida) return;
        const iniciado = await onIniciar({
            origen: origen.trim(),
            destino: destino.trim(),
            distanciaPrevistaKm: Number(rutaCalculada.distanciaKm.toFixed(2)),
            combustiblePrevistoLitros: Number((rutaCalculada.distanciaKm * Number(rendimientoLitros) / 100).toFixed(2)),
            kilometrajeInicio: Number(kilometrajeInicio),
            fotoInicio: await leerAdjunto(fotoInicio),
            cargaDescripcion: descripcionCarga.trim(),
            destinatarioNombre: destinatario.trim(),
            destinatarioTelefono: telefonoDestinatario.trim()
        });
        if (iniciado) {
            setOrigen("");
            setDestino("");
            setOrigenCalculado("");
            setDestinoCalculado("");
            setRendimientoLitros("9");
            setKilometrajeInicio("");
            setFotoInicio(null);
            setDescripcionCarga("");
            setDestinatario("");
            setTelefonoDestinatario("");
            formularioInicioRef.current?.reset();
        }
    }

    async function guardarCombustible(evento) {
        evento.preventDefault();
        const guardado = await onCombustible(viajeActivo.id, {
            litros: Number(litros),
            precio: Number(precio),
            factura: await leerAdjunto(factura)
        });
        if (guardado) {
            setLitros("");
            setPrecio("");
            setFactura(null);
            formularioCombustibleRef.current?.reset();
        }
    }

    async function terminarViaje(evento) {
        evento.preventDefault();
        const terminado = await onFinalizar(viajeActivo.id, {
            kilometrajeFinal: Number(kilometrajeFinal),
            fotoFinal: await leerAdjunto(fotoFinal)
        });
        if (terminado) {
            setKilometrajeFinal("");
            setFotoFinal(null);
            formularioFinalRef.current?.reset();
        }
    }

    if (esAdmin) {
        return (
            <section className="panel-blanco panel-planificar">
                <div className="panel-titulo">
                    <span className="panel-titulo-icono"><Icono nombre="users" /></span>
                    <div><h2>Seguimiento de la flota</h2><p>Vista administrativa de los recorridos activos y envíos.</p></div>
                </div>
                {viajeActivo ? (
                    <div className="seguimiento-admin">
                        <span className="estado-en-curso"><i /> EN CURSO</span>
                        <h3>{viajeActivo.origen} <span>→</span> {viajeActivo.destino}</h3>
                        <p>Conductor: <strong>{viajeActivo.conductorNombre}</strong></p>
                        <p>Envío: {viajeActivo.cargaDescripcion}</p>
                        <div className="datos-viaje">
                            <span><small>Distancia prevista</small><strong>{formatoNumero(viajeActivo.distanciaPrevistaKm)} km</strong></span>
                            <span><small>Odómetro de salida</small><strong>{formatoNumero(viajeActivo.kilometrajeInicio)} km</strong></span>
                            <span><small>Destinatario</small><strong>{viajeActivo.destinatarioNombre}</strong></span>
                        </div>
                    </div>
                ) : <p className="estado-vacio">No hay recorridos activos en este momento.</p>}
            </section>
        );
    }

    if (viajeActivo) {
        return (
            <section className="panel-blanco panel-activo">
                <div className="panel-titulo">
                    <span className="estado-en-curso"><i /> EN CURSO</span>
                    <div><h2>Recorrido activo #{viajeActivo.id}</h2><p>{viajeActivo.origen} → {viajeActivo.destino}</p></div>
                </div>
                <div className="detalle-envio">
                    <span className="detalle-envio-icono">▣</span>
                    <div><small>ENVÍO EN TRÁNSITO</small><strong>{viajeActivo.cargaDescripcion}</strong><p>Entrega a {viajeActivo.destinatarioNombre} · {viajeActivo.destinatarioTelefono}</p></div>
                </div>
                <div className="datos-viaje">
                    <span><small>Distancia prevista</small><strong>{formatoNumero(viajeActivo.distanciaPrevistaKm)} km</strong></span>
                    <span><small>Combustible estimado</small><strong>{formatoNumero(viajeActivo.combustiblePrevistoLitros)} L</strong></span>
                    <span><small>Odómetro de salida</small><strong>{formatoNumero(viajeActivo.kilometrajeInicio)} km</strong></span>
                </div>
                {llegadaEstimada && (
                    <div className="llegada-estimada" role="status">
                        <span aria-hidden="true">◷</span>
                        <div><small>LLEGADA APROXIMADA</small><strong>{formatearLlegada(llegadaEstimada)}</strong></div>
                    </div>
                )}
                <form className="form-combustible" onSubmit={guardarCombustible} ref={formularioCombustibleRef}>
                    <h3>Registrar carga de combustible</h3>
                    <div className="form-grid-3">
                        <label className="campo-operacion">Litros cargados<input type="number" min="0.1" step="0.01" value={litros} onChange={(e) => setLitros(e.target.value)} placeholder="0.00" required /></label>
                        <label className="campo-operacion">Total pagado (USD)<input type="number" min="0" step="0.01" value={precio} onChange={(e) => setPrecio(e.target.value)} placeholder="0.00" required /></label>
                        <label className="campo-operacion">Factura de gasolina<input className="input-archivo" type="file" accept="image/jpeg,image/png,image/webp,application/pdf" aria-label="Selecciona la factura de gasolina" title="Selecciona una imagen o PDF" onChange={(e) => setFactura(e.target.files?.[0] || null)} /><small>Imagen o PDF · máx. 2 MB</small></label>
                    </div>
                    <button className="boton-outline" type="submit" disabled={procesando}>Guardar carga</button>
                </form>
                <form className="form-finalizar" onSubmit={terminarViaje} ref={formularioFinalRef}>
                    <div className="form-separador"><span>CIERRE DEL RECORRIDO</span></div>
                    <div className="form-grid-2">
                        <label className="campo-operacion">Kilometraje final (km)<input type="number" min={viajeActivo.kilometrajeInicio} step="0.1" value={kilometrajeFinal} onChange={(e) => setKilometrajeFinal(e.target.value)} placeholder="Lectura actual del odómetro" required /></label>
                        <label className="campo-operacion">Foto del odómetro final<input className="input-archivo" type="file" accept="image/jpeg,image/png,image/webp" aria-label="Selecciona la foto del odómetro final" title="Selecciona una imagen del odómetro" onChange={(e) => setFotoFinal(e.target.files?.[0] || null)} required /><small>JPG, PNG o WebP · máx. 2 MB</small></label>
                    </div>
                    <button className="boton-verde" type="submit" disabled={procesando}>{procesando ? "Guardando…" : "Finalizar recorrido"}</button>
                </form>
            </section>
        );
    }

    return (
        <section className="panel-blanco panel-planificar">
            <div className="panel-titulo">
                <span className="panel-titulo-icono"><Icono nombre="route" /></span>
                <div><h2>Planifica tu recorrido</h2><p>Calcula la ruta y registra el kilometraje de salida.</p></div>
            </div>
            <form onSubmit={iniciarViaje} ref={formularioInicioRef}>
                <div className="form-grid-2">
                    <LugarAutocomplete
                        id="punto-partida"
                        label="Punto de partida"
                        value={origen}
                        onChange={setOrigen}
                        googleMaps={googleMaps}
                        placeholder="Ej. Quito, Ecuador"
                    />
                    <LugarAutocomplete
                        id="punto-llegada"
                        label="Punto de llegada"
                        value={destino}
                        onChange={setDestino}
                        googleMaps={googleMaps}
                        placeholder="Ej. Guayaquil, Ecuador"
                    />
                </div>
                <button className="boton-outline boton-calcular" type="button" onClick={solicitarRuta} disabled={!googleMaps || rutaCalculando}>
                    {rutaCalculando ? "Calculando ruta…" : "⌖ Calcular ruta en Google Maps"}
                </button>
                {rutaCalculada && (
                    <div className="estimado-ruta">
                        <span><small>Distancia prevista</small><strong>{formatoNumero(rutaCalculada.distanciaKm)} km</strong></span>
                        <span><small>Tiempo estimado</small><strong>{Math.floor(rutaCalculada.duracion / 3600)} h {Math.round((rutaCalculada.duracion % 3600) / 60)} min</strong></span>
                        <span><small>Gasolina prevista</small><strong>{formatoNumero(rutaCalculada.distanciaKm * Number(rendimientoLitros) / 100)} L</strong></span>
                    </div>
                )}
                <label className="campo-operacion campo-rendimiento">Consumo promedio del vehículo (L / 100 km)<input type="number" min="0.1" max="100" step="0.1" value={rendimientoLitros} onChange={(e) => setRendimientoLitros(e.target.value)} placeholder="Ej. 25" required /><small>Ajusta el valor según el rendimiento habitual del vehículo.</small></label>
                <div className="form-separador"><span>DETALLES DE SALIDA Y ENTREGA</span></div>
                <div className="form-grid-2">
                    <label className="campo-operacion">Kilometraje inicial (km)<input type="number" min="0" step="0.1" value={kilometrajeInicio} onChange={(e) => setKilometrajeInicio(e.target.value)} placeholder="Ej. 124580" required /></label>
                    <label className="campo-operacion">Foto del odómetro<input className="input-archivo" type="file" accept="image/jpeg,image/png,image/webp" aria-label="Selecciona la foto del odómetro inicial" title="Selecciona una imagen del odómetro" onChange={(e) => setFotoInicio(e.target.files?.[0] || null)} required /><small>JPG, PNG o WebP · máx. 2 MB</small></label>
                    <label className="campo-operacion campo-completo">Descripción de la carga<input value={descripcionCarga} onChange={(e) => setDescripcionCarga(e.target.value)} placeholder="Qué transportas y condiciones relevantes" required maxLength={500} /></label>
                    <label className="campo-operacion">Persona que recibe<input value={destinatario} onChange={(e) => setDestinatario(e.target.value)} placeholder="Nombre del destinatario" required maxLength={120} /></label>
                    <label className="campo-operacion">Teléfono de entrega<input type="tel" value={telefonoDestinatario} onChange={(e) => setTelefonoDestinatario(e.target.value)} placeholder="+593 99 000 0000" required maxLength={40} /></label>
                </div>
                <button className="boton-verde boton-iniciar" type="submit" disabled={!rutaValida || procesando}>
                    {procesando ? "Registrando recorrido…" : "Iniciar recorrido"}
                </button>
            </form>
        </section>
    );
}

// Vincula una entrada editable con las sugerencias de Google Places.
// Vincula una entrada editable con las sugerencias de Google Places.
function LugarAutocomplete({ id, label, value, onChange, googleMaps, placeholder }) {
    const [sugerencias, setSugerencias] = useState([]);
    const [abierto, setAbierto] = useState(false);
    const solicitudRef = useRef(0);
    const seleccionadoRef = useRef("");
    const tokenSesionRef = useRef(null);

    useEffect(() => {
        if (value === seleccionadoRef.current) {
            return undefined;
        }
        if (!googleMaps?.AutocompleteSuggestion || value.trim().length < 3) {
            return undefined;
        }
        let vigente = true;
        const idSolicitud = ++solicitudRef.current;
        const temporizador = window.setTimeout(() => {
            if (!tokenSesionRef.current) {
                tokenSesionRef.current = new googleMaps.AutocompleteSessionToken();
            }
            googleMaps.AutocompleteSuggestion.fetchAutocompleteSuggestions({
                input: value.trim(),
                language: "es",
                region: "ec",
                sessionToken: tokenSesionRef.current
            }).then(({ suggestions: resultados }) => {
                if (!vigente || solicitudRef.current !== idSolicitud) return;
                setSugerencias((resultados || [])
                    .filter((resultado) => resultado.placePrediction)
                    .map((resultado) => resultado.placePrediction));
                setAbierto(true);
            }).catch(() => {
                if (vigente && solicitudRef.current === idSolicitud) setSugerencias([]);
            });
        }, 250);
        return () => {
            vigente = false;
            window.clearTimeout(temporizador);
        };
    }, [googleMaps, value]);

    async function seleccionar(prediccion) {
        const textoPrediccion = prediccion.text.toString();
        setSugerencias([]);
        setAbierto(false);
        try {
            const lugar = prediccion.toPlace();
            await lugar.fetchFields({ fields: ["formattedAddress"] });
            const direccion = lugar.formattedAddress || textoPrediccion;
            seleccionadoRef.current = direccion;
            onChange(direccion);
        } catch {
            tokenSesionRef.current = null;
            seleccionadoRef.current = textoPrediccion;
            onChange(textoPrediccion);
        } finally {
            tokenSesionRef.current = null;
        }
    }

    return (
        <div className="campo-operacion campo-autocomplete">
            <label htmlFor={id}>{label}</label>
            <input
                id={id}
                value={value}
                onChange={(evento) => {
                    seleccionadoRef.current = "";
                    onChange(evento.target.value);
                    setSugerencias([]);
                    setAbierto(true);
                    if (!evento.target.value.trim()) tokenSesionRef.current = null;
                }}
                onFocus={() => sugerencias.length > 0 && setAbierto(true)}
                onBlur={() => setAbierto(false)}
                placeholder={placeholder}
                autoComplete="off"
                role="combobox"
                aria-autocomplete="list"
                aria-expanded={abierto && sugerencias.length > 0}
                aria-controls={`${id}-sugerencias`}
                required
            />
            {abierto && sugerencias.length > 0 && (
                <ul className="autocomplete-sugerencias" id={`${id}-sugerencias`} role="listbox">
                    {sugerencias.map((sugerencia) => (
                        <li key={sugerencia.placeId} role="presentation">
                            <button
                                type="button"
                                role="option"
                                aria-selected="false"
                                onMouseDown={(evento) => evento.preventDefault()}
                                onClick={() => seleccionar(sugerencia)}
                            >
                                {sugerencia.text.toString()}
                            </button>
                        </li>
                    ))}
                </ul>
            )}
        </div>
    );
}

function formatearLlegada(fecha) {
    return new Intl.DateTimeFormat("es-EC", {
        weekday: "short",
        hour: "2-digit",
        minute: "2-digit"
    }).format(fecha);
}

function formatoNumero(valor) {
    return new Intl.NumberFormat("es-EC", { maximumFractionDigits: 1 }).format(valor || 0);
}

export default PanelRecorrido;
