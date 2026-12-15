# Prueba de saturación del simulador Andes Transporte

[Informe de una página](../informe-saturacion.pdf) · [Simulador](../../frontend/simulador-externo/Simulador.jsx) · [Prueba en Edge](../../frontend/tests/saturacion.mjs) · [Verificación JDBC](../../src/test/java/edu/org/trucktrack/integracion/MedicionSimulador.java)

## Cómo repetirla

Se necesita el entorno del proyecto, con Java 25, Maven, PostgreSQL, Node, Edge y las dependencias de frontend. La cuenta de PostgreSQL debe poder crear un esquema de prueba. La configuración parte de application.properties y admite SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME y SPRING_DATASOURCE_PASSWORD. Usar una base de pruebas local.

Ejecutar desde la raíz en PowerShell.

```powershell
npm.cmd --prefix frontend ci
npm.cmd --prefix frontend run build:simulador
mvn "-Dtest=IntegracionConductoresPostgresTest#medirDesdeSimulador" "-Dtrucktrack.soap.it=true" "-Dtrucktrack.saturacion=true" test
```

Spring Boot publica los endpoints en un puerto aleatorio. La prueba abre un esquema exclusivo, configura una credencial temporal y levanta la compilación de React con Vite preview. Playwright rellena la pantalla real y pulsa el botón de envío en Edge sin interfaz visible. El proxy redirige las llamadas a ese servidor de pruebas. No se utilizan respuestas simuladas de SOAP.

Cada ejecución escribe los resultados en target/saturacion. Con Python y PyMuPDF instalados, `python scripts/informe-saturacion.py --archivar` valida la serie completa y actualiza las evidencias, la tabla [resultados.csv](resultados.csv) y el PDF. Sin ese argumento vuelve a generar el PDF y la tabla desde los JSON archivados. El generador verifica que sigan cumpliéndose las conclusiones de esta serie antes de sobrescribir el informe. El esquema se elimina al finalizar el conjunto de pruebas. Las mediciones archivadas aquí corresponden al informe entregado. El archivo .log de cada caso en target/saturacion recoge los posibles errores del navegador.

## Criterios de comparación

- A usa el archivo de 10.000 conductores. B usa dos archivos equivalentes de 10.000 filas con desplazamientos de 60.000 y 70.000 en el generador. Ambos candidatos se comparan por tiempo total. Las solicitudes SOAP se cuentan en el navegador. Cada carga hace una consulta final adicional.
- C usa el archivo de 50.000 filas con incidencias intencionales. El rendimiento cuenta todas las filas enviadas, incluidas las rechazadas. Las cifras de altas, duplicados y rechazos se leen de la tabla de cargas.
- D usa contextos independientes del navegador. Cada uno envía 10.000 registros distintos con desplazamientos de 80.000, 90.000 y 100.000. El tiempo común va desde el inicio más temprano hasta el último fin. El campo solapamientoMs mide cuánto tiempo estuvieron activas a la vez las tres cargas. Cada sesión comparte servidor y base de datos. HikariCP se muestrea cada 5 ms. Los picos son observaciones y pueden omitir eventos más breves.
- Los tiempos A a D incluyen la espera de cada respuesta y el procesamiento de los lotes posteriores en el navegador. Excluyen la apertura de Edge, la lectura inicial del CSV, la preparación del primer sobre y la consulta SOAP final. Se usa el reloj del navegador antes del primer envío y justo antes de consultar el resumen.
- E toma las primeras 50.000 filas insertadas por clave en una tabla temporal sin índices. Se ejecuta ANALYZE, se consulta la misma cédula antes y después de crear un índice B-tree y se conserva la mediana de 11 tiempos de ejecución por variante tras un calentamiento descartado. Se excluyen planificación y creación del índice.

```sql
CREATE TEMP TABLE muestra AS
SELECT * FROM conductores_externos ORDER BY clave LIMIT 50000;
ANALYZE muestra;
-- En psql, guardar la última cédula para repetir la misma consulta.
SELECT cedula AS objetivo FROM muestra ORDER BY clave OFFSET 49999 LIMIT 1 \gset
PREPARE sin_indice(text) AS SELECT * FROM muestra WHERE cedula = $1;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE sin_indice(:'objetivo');
CREATE INDEX muestra_cedula ON muestra(cedula);
PREPARE con_indice(text) AS SELECT * FROM muestra WHERE cedula = $1;
EXPLAIN (ANALYZE, BUFFERS) EXECUTE con_indice(:'objetivo');
```

## Interpretación

Cada configuración de carga se ejecuta una vez en orden A, B, C, D sobre el mismo servidor. El calentamiento de la JVM, la caché y el crecimiento de la tabla pueden influir en la comparación. Las cifras describen esta ejecución local y no establecen el máximo de conexiones, el volumen de producción sostenible ni un límite universal del sistema.
