# Viajes y combustible

## Instalación

Para una demostración en una base vacía con PostgreSQL y PostGIS, ejecutar [bd.sql](../bd.sql) una vez desde pgAdmin o psql. El usuario de instalación necesita poder habilitar postgis y pgcrypto. El script comprueba que no haya tablas de la aplicación en el esquema y guarda cinco filas por tabla en una sola transacción. Las cinco cuentas de ejemplo tienen contraseñas aleatorias descartadas. Para probar un viaje, registrar un conductor desde React. El administrador se inicializa al arrancar Spring con las [variables de entorno](seguridad.md).

En una instalación existente, respaldar la base y usar los scripts de inicialización de Spring. Las nuevas claves primarias y CHECK declaradas dentro de CREATE TABLE solo se aplican a tablas nuevas. El índice único de viajes activos requiere resolver previamente cualquier duplicado detectado por esta consulta.

```sql
SELECT conductor_username, count(*) FROM viajes
WHERE estado = 'EN_CURSO' GROUP BY conductor_username HAVING count(*) > 1;
```

El [modelo entidad-relación](modelo-er.pdf) representa una instalación nueva. Las tablas de historial de importación quedan preparadas para el simulador. La importación actual todavía no las alimenta.

## Demostración

1. Como administrador, abrir Conductores y buscar por ruta. El listado devuelve 20 filas por página y el total en X-Total-Count.
2. Como conductor, iniciar un recorrido con la foto del odómetro. Abrir Viajes y pulsar **Ver entrega y combustible**.
3. Editar el destinatario. Agregar dos cargas, corregir el total de una y comprobar que se mantiene la factura si no se adjunta otra. Eliminar la segunda y revisar el gasto.
4. Cerrar el recorrido y comprobar que el detalle queda disponible en modo de consulta. Para demostrar la eliminación de un viaje, crear otro sin cargas ni alertas de ruta.

| Recurso | Métodos |
|---|---|
| /api/conductores | GET con pagina, limite, placa, ruta y estado, POST |
| /api/conductores/{id} | GET, PUT, DELETE |
| /api/v1/viajes | GET, POST |
| /api/v1/viajes/{id} | GET, PUT de datos de entrega, DELETE |
| /api/v1/viajes/{id}/combustible | GET, POST |
| /api/v1/viajes/{id}/combustible/{carga} | GET, PUT, DELETE |
| /api/v1/viajes/{id}/finalizar | POST |

## Prueba de reversión

```powershell
mvn "-Dtrucktrack.viaje.it=true" "-Dtest=ViajePostgresTest" test
```

La prueba usa esquemas temporales con nombre aleatorio. En el cierre se fuerza un rechazo de la notificación después de actualizar el viaje. Se comprueba el conflicto 409, el estado EN_CURSO y la ausencia de kilometraje final. Al quitar la restricción de prueba se confirma el cierre con su notificación. La conexión es la misma desde setAutoCommit(false) hasta commit o rollback.
