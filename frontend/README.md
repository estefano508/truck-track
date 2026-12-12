# Ruta+ · Gestión de flota

Panel para planificar recorridos, registrar entregas, controlar combustible y comparar la distancia prevista con la lectura real del odómetro. Los administradores consultan la flota completa; cada conductor ve únicamente sus recorridos, reportes y notificaciones.

## Puesta en marcha

1. Configura PostgreSQL con PostGIS y las credenciales indicadas en `src/main/resources/application.properties`. Al iniciar el backend, `schema.sql` prepara las tablas y el índice espacial; el importador carga de forma idempotente el GeoJSON incluido.
2. Desde la raíz del proyecto inicia el API: `.\mvnw.cmd spring-boot:run`.
3. Copia `.env.example` como `.env.local` en esta carpeta y define una clave de Google Maps restringida para el dominio local.
4. Habilita en el proyecto de Google Cloud Maps JavaScript API, Routes API y Places API (New). Restringe la clave por referente HTTP y limita las APIs habilitadas.
5. Ejecuta `npm install` y `npm run dev`. Abre la URL que muestra Vite.

Google Maps requiere una clave válida para mostrar el mapa, calcular rutas con Routes API y localizar gasolineras con Places API (New). Sin ella, la aplicación explica cómo habilitarlo y el resto del panel continúa disponible.

## Accidentes viales históricos

El backend importa `src/main/resources/Data/siniestros_ant_2026.geojson` en `accidentes_viales`, conserva el ID y las propiedades GeoJSON originales, y guarda los puntos en PostGIS con SRID 4326. El archivo publica 10.747 ubicaciones; sus metadatos indican que cinco de los 10.752 eventos no tienen una ubicación utilizable. Esos eventos no se geocodifican ni se inventan coordenadas. Las importaciones posteriores omiten IDs ya existentes.

Al calcular una ruta, se consulta un corredor de 500 m alrededor de toda la geometría devuelta por Google Maps. El mapa muestra puntos de siniestro y concentraciones agrupadas en celdas aproximadas de 1 km, con fallecidos y lesionados. Son registros históricos, no predicciones ni alertas de tráfico en tiempo real.

API de consulta: `GET /api/v1/accidentes`, `GET /api/v1/accidentes/zona/{1|2}`, `GET /api/v1/accidentes/cercanos?latitud=...&longitud=...&radioMetros=...`, `POST /api/v1/accidentes/ruta` y `GET /api/v1/accidentes/estadisticas`. El análisis de ruta recibe `puntos` con `latitud` y `longitud` y `distanciaMetros` (1–5000).

El servicio SOAP publica el WSDL en `/ws/accidentes.wsdl` y ofrece operaciones para listar, buscar por zona o cercanía, analizar una ruta y consultar estadísticas.

El botón «Simular envío de alerta ECU 911» solo registra una simulación local asociada a la sesión en PostgreSQL y muestra confirmación. **No existe conexión real con ECU 911 ni se envía una alerta externa.**

## Recorridos y estimaciones

El conductor calcula la ruta con las direcciones de origen y destino, ajusta el consumo esperado del vehículo en litros por cada 100 km e ingresa el kilometraje y la foto del odómetro al salir. También registra la descripción de la carga y los datos de quien recibe. Durante el trayecto puede guardar litros, costo y factura de cada carga, solicitar la gasolinera más cercana y finalizar con el odómetro y su fotografía.

El reporte compara la distancia de Google Maps con la diferencia entre las lecturas inicial y final del odómetro. La detección de desvíos utiliza la ubicación del dispositivo, solicita permiso al navegador y envía al administrador una notificación cuando el vehículo se aleja aproximadamente 300 m de la ruta calculada. La vigilancia de ubicación requiere que el panel permanezca abierto y que el navegador permita geolocalización.

Las imágenes y facturas se limitan a 2 MB; se admiten fotos JPG, PNG y WebP, y facturas en esos formatos o PDF.

## Roles y API

El registro público crea cuentas de conductor; el rol administrador debe asignarse desde la administración de usuarios/base de datos. El backend sirve los recorridos con `ViajeServlet` y distribuye responsabilidades entre `ViajeService`, `ViajeRepository` y `JdbcViajeRepository`. Las rutas de conductores requieren rol `ADMIN`; los viajes y alertas se filtran por la sesión, excepto para administradores.

Rutas principales: `GET/POST /api/v1/viajes`, `POST /api/v1/viajes/{id}/finalizar`, `POST /api/v1/viajes/{id}/combustible`, `POST /api/v1/viajes/{id}/alerta` y `GET /api/v1/viajes/notificaciones`.
