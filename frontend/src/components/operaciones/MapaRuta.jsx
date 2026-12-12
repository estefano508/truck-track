import { useEffect, useRef, useState } from "react";
import { analizarRuta, simularAlertaEcu911 } from "../../services/accidenteService";
import Icono from "../Icono";

let cargaGoogle;

// Comparte la carga del SDK entre instancias del mapa.
function cargarGoogleMaps(apiKey) {
    if (window.google?.maps) return Promise.resolve(window.google.maps);
    if (cargaGoogle) return cargaGoogle;
    cargaGoogle = new Promise((resolve, reject) => {
        const script = document.createElement("script");
        script.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(apiKey)}&v=weekly`;
        script.async = true;
        script.onload = () => resolve(window.google.maps);
        script.onerror = () => {
            cargaGoogle = null;
            reject(new Error("No se pudo cargar Google Maps. Revisa la clave y las APIs habilitadas."));
        };
        document.head.appendChild(script);
    });
    return cargaGoogle;
}

// Coordina el mapa, el cálculo de trayectos y el seguimiento del vehículo.
function MapaRuta({ solicitudRuta, seguimientoActivo, onRutaCalculada, onRutaFinalizada, onMapsLoaded, onDesviacion, onAviso }) {
    const contenedorRef = useRef(null);
    const mapaRef = useRef(null);
    const RouteRef = useRef(null);
    const PlaceRef = useRef(null);
    const polilineasRef = useRef([]);
    const marcadoresGasRef = useRef([]);
    const marcadoresAccidentesRef = useRef([]);
    const zonasRiesgoRef = useRef([]);
    const rutaSeguimientoRef = useRef(null);
    const ultimaAlertaRef = useRef(0);
    const apiKey = import.meta.env.VITE_GOOGLE_MAPS_API_KEY;
    const [estadoMapa, setEstadoMapa] = useState(apiKey ? "cargando" : "sin-clave");
    const [versionRuta, setVersionRuta] = useState(0);
    const [analisisAccidentes, setAnalisisAccidentes] = useState(null);
    const [enviandoSimulacion, setEnviandoSimulacion] = useState(false);

    // Inicializa el mapa cuando el SDK está disponible.
    useEffect(() => {
        if (!apiKey) return undefined;
        let vigente = true;
        cargarGoogleMaps(apiKey)
            .then(async (maps) => {
                if (!vigente || !contenedorRef.current) return;
                const [, routes, places] = await Promise.all([
                    maps.importLibrary("maps"),
                    maps.importLibrary("routes"),
                    maps.importLibrary("places"),
                    maps.importLibrary("geometry")
                ]);
                if (!vigente || !contenedorRef.current) return;
                mapaRef.current = new maps.Map(contenedorRef.current, {
                    center: { lat: -0.1807, lng: -78.4678 },
                    zoom: 12,
                    mapTypeControl: false,
                    streetViewControl: false,
                    fullscreenControl: true,
                    clickableIcons: false
                });
                RouteRef.current = routes.Route;
                PlaceRef.current = places.Place;
                onMapsLoaded?.({
                    maps,
                    AutocompleteSuggestion: places.AutocompleteSuggestion,
                    AutocompleteSessionToken: places.AutocompleteSessionToken
                });
                setEstadoMapa("listo");
            })
            .catch((error) => {
                if (vigente) setEstadoMapa(error.message);
            });
        return () => { vigente = false; };
    }, [apiKey, onMapsLoaded]);

    // Dibuja cada solicitud de trayecto y propaga el resultado al panel.
    useEffect(() => {
        if (!solicitudRuta || !RouteRef.current || !mapaRef.current) return;
        const idSolicitud = solicitudRuta.nonce || solicitudRuta.id;
        let vigente = true;
        limpiarRuta();
        limpiarMarcadoresGas();
        limpiarCapaAccidentes();
        setAnalisisAccidentes(null);
        limpiarCapaAccidentes();
        setAnalisisAccidentes(null);
        rutaSeguimientoRef.current = null;
        async function calcular() {
            try {
                const { routes } = await RouteRef.current.computeRoutes({
                    origin: solicitudRuta.origen,
                    destination: solicitudRuta.destino,
                    travelMode: "DRIVING",
                    routingPreference: "TRAFFIC_AWARE",
                    fields: ["path", "distanceMeters", "durationMillis", "viewport"]
                });
                if (!vigente) return;
                const ruta = routes?.[0];
                if (!ruta?.path?.length || ruta.distanceMeters == null || ruta.durationMillis == null) {
                    onAviso?.("Google Maps no encontró una ruta en automóvil para esos puntos.");
                    onRutaCalculada?.(null);
                    return;
                }
                limpiarMarcadoresGas();
                polilineasRef.current = ruta.createPolylines();
                polilineasRef.current.forEach((polilinea) => polilinea.setOptions({
                    strokeColor: "#14966d",
                    strokeWeight: 6,
                    strokeOpacity: 0.9
                }));
                polilineasRef.current.forEach((polilinea) => polilinea.setMap(mapaRef.current));
                rutaSeguimientoRef.current = ruta.path;
                if (ruta.viewport) {
                    mapaRef.current.fitBounds(ruta.viewport);
                }
                setVersionRuta((version) => version + 1);
                onRutaCalculada?.({
                    distanciaKm: ruta.distanceMeters / 1000,
                    duracion: ruta.durationMillis / 1000,
                    path: ruta.path
                });
                try {
                    const puntos = ruta.path.map((punto) => {
                        const coordenadas = typeof punto.toJSON === "function" ? punto.toJSON() : punto;
                        return { latitud: coordenadas.lat, longitud: coordenadas.lng };
                    });
                    const analisis = await analizarRuta(puntos);
                    if (!vigente) return;
                    setAnalisisAccidentes(analisis);
                    mostrarAnalisisEnMapa(analisis);
                } catch (error) {
                    if (vigente) onAviso?.(`No se pudo analizar el historial de accidentes de la ruta: ${error.message}`);
                }
            } catch (error) {
                if (vigente) {
                    onAviso?.(`No se pudo calcular la ruta con Routes API: ${error.message}`);
                    onRutaCalculada?.(null);
                }
            } finally {
                if (vigente) onRutaFinalizada?.(idSolicitud);
            }
        }
        calcular();
        return () => { vigente = false; };
    }, [solicitudRuta, estadoMapa, onAviso, onRutaCalculada, onRutaFinalizada]);

    function limpiarRuta() {
        polilineasRef.current.forEach((polilinea) => polilinea.setMap(null));
        polilineasRef.current = [];
    }

    function limpiarMarcadoresGas() {
        marcadoresGasRef.current.forEach((marcador) => marcador.setMap(null));
        marcadoresGasRef.current = [];
    }

    function limpiarCapaAccidentes() {
        marcadoresAccidentesRef.current.forEach((marcador) => marcador.setMap(null));
        marcadoresAccidentesRef.current = [];
        zonasRiesgoRef.current.forEach((zona) => zona.setMap(null));
        zonasRiesgoRef.current = [];
    }

    function mostrarAnalisisEnMapa(analisis) {
        if (!mapaRef.current || !window.google?.maps) return;
        const maps = window.google.maps;
        limpiarCapaAccidentes();
        analisis.accidentes.forEach((accidente) => {
            const iconoAlerta = [
                '<svg xmlns="http://www.w3.org/2000/svg" width="36" height="36" viewBox="0 0 36 36">',
                '<path d="M18 2 34 31H2L18 2Z" fill="#bd3d35" stroke="#fff" stroke-width="2" stroke-linejoin="round"/>',
                '<path d="M18 11v9" stroke="#fff" stroke-width="3" stroke-linecap="round"/>',
                '<circle cx="18" cy="25" r="1.7" fill="#fff"/>',
                "</svg>"
            ].join("");
            const marcador = new maps.Marker({
                map: mapaRef.current,
                position: { lat: accidente.latitud, lng: accidente.longitud },
                title: `Siniestro histórico: ${accidente.fallecidos} fallecidos y ${accidente.lesionados} lesionados`,
                icon: {
                    url: `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(iconoAlerta)}`,
                    scaledSize: new maps.Size(36, 36),
                    anchor: new maps.Point(18, 30)
                },
                zIndex: 2
            });
            marcadoresAccidentesRef.current.push(marcador);
        });
        analisis.zonasRiesgo.forEach((zona) => {
            const color = zona.nivel === "ALTO" ? "#bd3d35" : zona.nivel === "MEDIO" ? "#e39b34" : "#547da6";
            const circulo = new maps.Circle({
                map: mapaRef.current,
                center: { lat: zona.latitud, lng: zona.longitud },
                radius: 500,
                strokeColor: color,
                strokeOpacity: 0.8,
                strokeWeight: 1,
                fillColor: color,
                fillOpacity: 0.2,
                clickable: true,
            });
            zonasRiesgoRef.current.push(circulo);
        });
    }

    async function enviarAlertaSimulada() {
        if (!analisisAccidentes || enviandoSimulacion) return;
        const zona = analisisAccidentes.zonasRiesgo[0];
        const accidente = analisisAccidentes.accidentes[0];
        const coordenadas = zona
            ? { latitud: zona.latitud, longitud: zona.longitud }
            : accidente ? { latitud: accidente.latitud, longitud: accidente.longitud } : {};
        setEnviandoSimulacion(true);
        try {
            const resultado = await simularAlertaEcu911(coordenadas);
            onAviso?.(resultado.mensaje, "alerta");
        } catch (error) {
            onAviso?.(`No se pudo registrar la simulación: ${error.message}`, "error");
        } finally {
            setEnviandoSimulacion(false);
        }
    }

    // Observa la posición y comprueba la distancia con el trayecto planificado.
    useEffect(() => {
        if (!seguimientoActivo || estadoMapa !== "listo" || !navigator.geolocation) return undefined;
        const path = rutaSeguimientoRef.current;
        if (!path?.length) return undefined;
        const maps = window.google.maps;
        const watcher = navigator.geolocation.watchPosition(({ coords }) => {
            const punto = new maps.LatLng(coords.latitude, coords.longitude);
            const enRuta = maps.geometry.poly.isLocationOnEdge(
                punto,
                new maps.Polyline({ path }),
                0.003
            );
            const ahora = Date.now();
            if (!enRuta && ahora - ultimaAlertaRef.current > 60_000) {
                ultimaAlertaRef.current = ahora;
                onDesviacion?.({ latitud: coords.latitude, longitud: coords.longitude });
            }
        }, () => onAviso?.("Activa la ubicación del dispositivo para detectar desvíos."), {
            enableHighAccuracy: true,
            maximumAge: 15_000,
            timeout: 20_000
        });
        return () => navigator.geolocation.clearWatch(watcher);
    }, [seguimientoActivo, estadoMapa, solicitudRuta, versionRuta, onDesviacion, onAviso]);

    async function mostrarGasolineraCercana() {
        if (estadoMapa !== "listo" || !mapaRef.current || !PlaceRef.current) return;
        const maps = window.google.maps;
        try {
            const ubicacion = await obtenerUbicacion();
            const { places } = await PlaceRef.current.searchNearby({
                fields: ["displayName", "location", "formattedAddress"],
                locationRestriction: { center: ubicacion, radius: 5000 },
                includedPrimaryTypes: ["gas_station"],
                maxResultCount: 20,
                rankPreference: "DISTANCE"
            });
            const estaciones = (places || []).filter((place) => place.location);
            if (!estaciones.length) {
                onAviso?.("No se encontraron gasolineras cercanas.");
                return;
            }
            const origen = new maps.LatLng(ubicacion.lat, ubicacion.lng);
            const estacion = estaciones.sort((a, b) =>
                maps.geometry.spherical.computeDistanceBetween(origen, a.location)
                - maps.geometry.spherical.computeDistanceBetween(origen, b.location)
            )[0];
            const { routes } = await RouteRef.current.computeRoutes({
                origin: ubicacion,
                destination: estacion.location,
                travelMode: "DRIVING",
                routingPreference: "TRAFFIC_AWARE",
                fields: ["path", "viewport"]
            });
            const ruta = routes?.[0];
            if (!ruta?.path?.length) {
                onAviso?.("No se pudo calcular la ruta a la gasolinera.");
                return;
            }
            limpiarRuta();
            limpiarMarcadoresGas();
            polilineasRef.current = ruta.createPolylines();
            polilineasRef.current.forEach((polilinea) => polilinea.setOptions({
                strokeColor: "#e39b34",
                strokeWeight: 6,
                strokeOpacity: 0.9
            }));
            polilineasRef.current.forEach((polilinea) => polilinea.setMap(mapaRef.current));
            const marcador = new maps.Marker({
                map: mapaRef.current,
                position: estacion.location,
                title: estacion.displayName || "Gasolinera cercana"
            });
            marcadoresGasRef.current.push(marcador);
            if (ruta.viewport) mapaRef.current.fitBounds(ruta.viewport);
            setVersionRuta((version) => version + 1);
            onAviso?.(`Ruta a ${estacion.displayName || "la gasolinera"}${estacion.formattedAddress ? `, ${estacion.formattedAddress}` : ""}.`);
        } catch (error) {
            onAviso?.(`No se pudo buscar una gasolinera cercana con Places API: ${error.message}`);
        }
    }

    function obtenerUbicacion() {
        if (!navigator.geolocation) {
            return Promise.resolve(mapaRef.current.getCenter().toJSON());
        }
        return new Promise((resolve) => {
            navigator.geolocation.getCurrentPosition(
                ({ coords }) => resolve({ lat: coords.latitude, lng: coords.longitude }),
                () => resolve(mapaRef.current.getCenter().toJSON()),
                { enableHighAccuracy: true, timeout: 7000 }
            );
        });
    }

    return (
        <section className="mapa-card">
            <div className="mapa-cabecera">
                <div>
                    <span className="etiqueta-seccion">SEGUIMIENTO DE RUTA</span>
                    <h2>Mapa de recorrido</h2>
                </div>
                <button className="boton-outline" type="button" onClick={mostrarGasolineraCercana}>
                    <span aria-hidden="true">⛽</span> Gasolinera cercana
                </button>
            </div>
            {estadoMapa === "sin-clave" ? (
                <div className="mapa-sin-clave">
                    <span aria-hidden="true">⌖</span>
                    <strong>Activa Google Maps</strong>
                    <p>Configura <code>VITE_GOOGLE_MAPS_API_KEY</code> en <code>frontend/.env.local</code> para calcular y visualizar rutas.</p>
                </div>
            ) : estadoMapa !== "listo" ? (
                <div className="mapa-sin-clave"><span className="spinner" /><p>{estadoMapa === "cargando" ? "Cargando el mapa…" : estadoMapa}</p></div>
            ) : null}
            <div className={`mapa-lienzo${estadoMapa === "listo" ? "" : " mapa-lienzo-oculto"}`} ref={contenedorRef} />
            {analisisAccidentes && (
                <div className="mapa-analisis" role="status">
                    <strong>Historial cercano a la ruta</strong>
                    <div className="mapa-analisis-indicadores">
                        <span><Icono nombre="warning" size={16} />{analisisAccidentes.accidentesCercanos} siniestros</span>
                        <span><Icono nombre="users" size={16} />{analisisAccidentes.fallecidos} fallecidos</span>
                        <span><Icono nombre="plus" size={16} />{analisisAccidentes.lesionados} lesionados</span>
                        <span><i className="leyenda-zona-riesgo" />{analisisAccidentes.zonasRiesgo.length} zonas de riesgo</span>
                    </div>
                    <small>Datos históricos; no son predicciones en tiempo real.</small>
                    {(analisisAccidentes.accidentesCercanos > 0 || analisisAccidentes.zonasRiesgo.length > 0) && (
                        <button className="boton-alerta-simulada" type="button" onClick={enviarAlertaSimulada} disabled={enviandoSimulacion}>
                            <Icono nombre="warning" size={15} />
                            {enviandoSimulacion ? "Registrando simulación…" : "Simular envío de alerta ECU 911"}
                        </button>
                    )}
                    <small className="alerta-simulada-nota">Simulación local: no existe conexión real con ECU 911.</small>
                </div>
            )}
            <div className="mapa-leyenda">
                <span><i className="leyenda-origen" /> Origen</span>
                <span><i className="leyenda-destino" /> Destino</span>
                <span><i className="leyenda-accidente" /> Siniestro histórico</span>
                <span><i className="leyenda-zona-riesgo" /> Concentración histórica</span>
                <span className="mapa-seguimiento">{seguimientoActivo ? "● Seguimiento activo" : "● Mapa listo"}</span>
            </div>
        </section>
    );
}

export default MapaRuta;
