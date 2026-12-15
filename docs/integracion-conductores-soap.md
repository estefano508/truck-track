# Truck-Track e Integración de Conductores SOAP

## Arquitectura del proyecto

Truck-Track usa Spring Boot 4.1.2 con Java 25, Spring MVC, Servlets, Spring JDBC, Validation y Spring Web Services. PostgreSQL guarda los registros operativos y PostGIS resuelve las consultas de proximidad. Vite compila la interfaz React 19, React Router administra las rutas y Google Maps alimenta el cálculo y seguimiento de trayectos.

| Área | Entrada y flujo | Persistencia |
| --- | --- | --- |
| Autenticación | `/api/v1/auth` ofrece `login`, `register`, `me` y `logout`. El controlador usa el servicio de autenticación y el filtro JWT. | `usuarios` tiene una clave interna, un nombre de usuario único e índices únicos para cédula y correo. |
| Conductores operativos | `/api/conductores` lista y registra. La ruta con ID consulta, actualiza y elimina mediante el servlet, el servicio, los DTO y el repositorio JDBC. | `conductores` tiene placa única, nombre descriptivo, ruta y estado. |
| Viajes | `/api/v1/viajes` lista y crea. Las subrutas `notificaciones`, `{id}/finalizar`, `{id}/combustible` y `{id}/alerta` gestionan el seguimiento. | `viajes` referencia al usuario conductor. `cargas_combustible` y `alertas_ruta` referencian al viaje. |
| Accidentes | REST en `/api/v1/accidentes`, con consultas por zona, proximidad, estadísticas, ruta y alerta simulada. SOAP en `/ws/accidentes.wsdl`. Un inicializador carga el GeoJSON incluido. | `accidentes_viales` guarda puntos SRID 4326 con índices GiST y propiedades JSONB. `alertas_ecu911_simuladas` guarda las alertas de prueba. |
| Conductores externos | React llama a `/api/v1/integracion-conductores`. El simulador envía lotes SOAP 1.1 directamente a Spring-WS. El cliente Java sigue disponible para ensayos de archivo completo. El endpoint delega al servicio de validación e importación y al repositorio JDBC. | `conductores_externos` tiene restricciones únicas sobre ID, placa y cédula. Una secuencia asigna placas de prueba. |

La tabla operativa exige ruta y estado y los viajes referencian usuarios del sistema. El directorio externo usa una tabla propia y el alta registra únicamente los datos del conductor. Al arrancar, Spring ejecuta el DDL aditivo en `conductores-integracion.sql`. La implementación reutiliza los validadores de cédula y placa, Jakarta Validation para el correo y el despachador SOAP. Apache Commons CSV 1.14.1 se usa en la importación y exportación.

## Ejecutar los dos sistemas

1. Preparar PostgreSQL siguiendo [la guía de operaciones](operaciones.md). Configurar las [variables de autenticación](seguridad.md) y definir `TRUCKTRACK_SOAP_TOKEN` en el entorno de Spring Boot. Usar una clave aleatoria ASCII sin espacios distinta de la clave JWT. Evitar variables VITE para este secreto.
2. En la raíz, ejecutar `mvn spring-boot:run`. La configuración local de conexión se toma de `src/main/resources/application.properties`. Hay una plantilla .example en esa carpeta.
3. Instalar las dependencias compartidas una vez con `npm.cmd --prefix frontend ci`. En terminales separadas ejecutar `npm.cmd --prefix frontend run dev` y `npm.cmd --prefix frontend run simulador`.
4. En [Andes Transporte](http://localhost:5174) ingresar la credencial, elegir el CSV completo y definir entre 1 y 1.000 filas por lote. La página tiene su propio punto de entrada, compilación y proxy SOAP. No requiere iniciar sesión en Truck Track.
5. Abrir [Truck Track](http://localhost:5173) como ADMIN y entrar en **Conductores → Integración SOAP → Historial de cargas externas**. Pulsar **Actualizar** y **Ver errores** para revisar las líneas. Hay 20 cargas por página y 50 incidencias por página.

El simulador escribe datos reales en la base configurada. Para comparar rendimientos utilizar una base de pruebas con el directorio vacío. El CSV debe tener una fila por línea física y los seis encabezados del generador. Se aceptan comas y comillas escapadas dentro de campos entrecomillados. La primera fila de datos es la línea 2.

## Responsabilidades del paquete integracion

| Paquete | Responsabilidad |
|---|---|
| config | Publicar el WSDL, limitar el tamaño del mensaje, traducir excepciones a SOAP Fault y comprobar el rol de administración. |
| controller | Exponer el directorio, el historial y los ensayos a React mediante HTTP y JWT. |
| soap.endpoint | Recibir el XML y convertirlo en solicitudes de servicio. CargasSoapEndpoint atiende lotes y ConductoresSoapEndpoint conserva las operaciones anteriores. |
| soap.xml | Crear y leer nodos con los espacios de nombres del contrato. |
| soap.client | Implementar ClienteEnsayos para el ensayo anterior de archivo completo. El nuevo simulador tiene su propio cliente en frontend/simulador-externo/soap.js. |
| model y dto | Representar el conductor y los datos de entrada y salida de cada carga. |
| service | ConductorExternoService comparte reglas entre REST y SOAP. CargaService valida la secuencia y abre una transacción por lote. |
| repository | Los contratos CargaRepository y ConductorExternoRepository separan los servicios de la implementación JDBC. |

La cabecera de la carga se bloquea durante el lote. El servidor requiere la siguiente línea pendiente y evita aplicar dos veces un lote ya confirmado para ese ID. El primer envío usa cargaId 0 y crea la cabecera. Un fallo de transporte al iniciar puede dejar una carga sin ID visible en el simulador. Consultar el historial antes de repetir el archivo. Si la transmisión se interrumpe, los lotes previos quedan guardados y el estado puede permanecer EN_PROCESO. No hay reanudación automática.

El tiempo que muestra la pantalla abarca la serie de llamadas enviarLote hasta la última confirmación. Excluye la lectura local y la consulta final. Los totales de cada respuesta son acumulados y las incidencias corresponden al lote enviado. La consulta independiente por ID devuelve los totales guardados.

## Contrato y acceso

Desde **Conductores → Integración SOAP**, el administrador puede dar de alta registros, filtrar el directorio, exportar el resultado y subir archivos. El botón **Ver WSDL** abre el contrato. En desarrollo Vite reenvía `/api` y `/ws` a Spring Boot.

- WSDL 1.1 generado por Spring-WS en `GET /ws/conductores.wsdl` y [GET /ws/conductores?wsdl](http://localhost:8080/ws/conductores?wsdl). El repositorio incluye una [copia con la dirección local](conductores.wsdl).
- Esquema `src/main/resources/conductores.xsd`, publicado en `GET /ws/conductoresSchema.xsd`.
- Dirección SOAP `POST /ws/conductores`, namespace `https://trucktrack.edu.org/conductores`, cabecera `Content-Type: text/xml; charset=UTF-8` y `Content-Length`.
- Las operaciones nuevas requieren `TRUCKTRACK_SOAP_TOKEN` incluso en localhost. El cliente envía la clave en la cabecera HTTP Authorization Bearer y en el elemento credencial del sobre. Las seis operaciones anteriores solo admiten acceso sin clave desde loopback cuando la variable está vacía. Usar HTTPS fuera del entorno local.

| Operación | Entradas | Respuesta |
| --- | --- | --- |
| `enviarLote` | credencial, cargaId, archivo, total, primeraLinea y de 1 a 1.000 conductores | ID, estado, totales e incidencias del lote con línea y motivo |
| `consultarCarga` | credencial y cargaId | Estado y totales acumulados |
| `registrarConductor` | `conductor` con ID, placa, nombre, apellido, cédula y correo | Conductor normalizado |
| `listarConductores` | Filtros opcionales, `pagina` desde cero y `limite` de 1 a 1.000 | Total filtrado y página ordenada por ID |
| `buscarConductorPorCedula` | `cedula` | Conductor cuando existe |
| `buscarConductorPorPlaca` | `placa` | Conductor cuando existe |
| `contarConductores` | Filtros opcionales | Total |
| `importarConductoresCSV` | `csv` en Base64 y opciones booleanas `prueba`, `sinGuardar`, `lotes` | Contadores y métricas |

Un alta inválida o duplicada produce SOAP Fault de cliente. En la operación anterior importarConductoresCSV, una cabecera CSV inválida, un archivo truncado con sintaxis inválida, una cancelación o un límite alcanzado interrumpen la importación completa y revierten la transacción. Las filas individuales con valores inválidos se contabilizan como rechazadas y las válidas continúan. Los errores internos producen SOAP Fault de servidor.

El intermediario reserva el identificador opcional `ejecucion` para iniciar y cancelar trabajos desde React. Los consumidores externos pueden omitirlo en sus llamadas SOAP directas.

## CSV UTF-8 e idempotencia

El separador es coma. Commons CSV interpreta campos entre comillas y admite los nombres de columnas en cualquier orden. Se acepta BOM UTF-8.

```csv
id,placa,nombre,apellido,cedula,correo
EXT-001,PAB-1234,Ana María,Pérez,1710034065,ana@example.test
```

```csv
cedula,nombre_completo,correo
1710034065,Ana María Pérez,ana@example.test
```

Activa **Generar datos faltantes de prueba** para usar el formato abreviado o dejar el ID o la placa vacíos en el completo. El último término de `nombre_completo` se usa como apellido y los anteriores como nombre. Se rechazan los nombres de un solo término. Usa el formato completo para conservar apellidos compuestos. Los IDs automáticos llevan el prefijo reservado `PRUEBA-` seguido de la cédula. La secuencia de placas puede dejar huecos tras ensayos y reintentos. Una colisión con un ID, una placa o una cédula ya existente cuenta como duplicado.

La cédula conserva sus 10 dígitos, ceros iniciales y verificación módulo 10. Se validan el tercer dígito, el prefijo provincial de la placa, la longitud de los campos y el correo. Los índices únicos y `ON CONFLICT DO NOTHING` hacen idempotente el estado de los registros al reenviar el archivo. El contador de duplicados refleja que los datos ya existían. En un ensayo con reversión, **registrados** representa filas insertadas dentro de la transacción de prueba.

## Archivos para la presentación

Desde la raíz se pueden reproducir los archivos en rutas nuevas. El generador conserva los archivos existentes.

```powershell
node scripts/generar-conductores-prueba.mjs 10000 datos/conductores_10000.csv
node scripts/generar-conductores-prueba.mjs 50000 datos/conductores_50000.csv completo mixto
```

En el archivo mixto cada grupo de 200 contiene una cédula incorrecta, un correo vacío, otro mal formado y un duplicado. Con el directorio vacío y las reglas de validación previstas se esperan 49.000 altas, 750 rechazos y 250 duplicados. Estos son valores de control para comparar con la ejecución real.

## Ensayos de rendimiento

1. Genera cada CSV en formato completo. Ejemplo en la raíz del repositorio:

   ```powershell
   node scripts/generar-conductores-prueba.mjs 10000 carga-10000.csv
   node scripts/generar-conductores-prueba.mjs 50000 carga-50000.csv
   node scripts/generar-conductores-prueba.mjs 100000 carga-100000.csv
   ```

2. Usa una base de pruebas, conserva activa la reversión y ejecuta primero **Línea base (fila por fila)** para cada tamaño.
3. Repite con **Lotes de 500** usando los mismos archivos y filtros de carga. Ejecuta varias repeticiones si vas a informar medianas o dispersión.
4. Compara las filas en el historial y aumenta volumen hasta observar una subida sostenida en tiempo por registro, un timeout o el límite del servicio. Una ejecución puede cancelarse desde la interfaz. El servidor comprueba la señal entre filas o lotes y antes de confirmar. Una sentencia JDBC en curso puede demorar la cancelación.

| Métrica | Cómo se mide |
| --- | --- |
| Filas | Filas CSV procesadas, insertadas, duplicadas y rechazadas. El encabezado queda fuera del conteo. |
| Ida y vuelta SOAP | Tiempo HTTP observado por el cliente, con el procesamiento del servidor incluido. La sobrecarga estimada resta el tiempo medido del servidor. Incluye transporte, serialización y parseo. |
| Lectura CSV | Decodificación UTF-8 y lectura de encabezado y registros. |
| PostgreSQL | Tiempo en operaciones JDBC de asignación e inserción. El total del servidor incluye también validación y confirmación o reversión. |
| Total del ensayo | Desde la preparación del XML SOAP en el intermediario hasta su respuesta procesada. La subida multipart del navegador ocurre antes. |
| Memoria y CPU | Máximo muestreado del heap JVM y milisegundos de CPU del hilo de importación. Los valores representan la JVM y el hilo, respectivamente. |
| Tamaño, errores y timeouts | Bytes del CSV y de ambos sobres SOAP, estado final y mensaje de error. |

Límites de la aplicación: 24 MiB de CSV, 500.000 filas, una importación activa, 180 s de procesamiento y 200 s para la llamada SOAP del intermediario. El historial conserva en memoria los últimos 40 ensayos del intermediario y se reinicia con el backend.

### Resultados locales

PostgreSQL 18 en Windows, Java 26.0.1 con compilación para Java 25, Spring Boot 4.1.2 y SOAP sobre loopback. Se usaron CSV completos y reversión en un esquema aislado. Cada fila de la tabla corresponde a una ejecución.

| Filas | Modo | SOAP ida y vuelta (s) | Servidor (s) | Lectura CSV (s) | PostgreSQL (s) | Heap máximo (MiB) | CPU del hilo (s) |
| ---: | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 10.000 | Fila a fila | 27,853 | 27,115 | 0,432 | 23,016 | 64,0 | 6,984 |
| 10.000 | Lotes | 8,800 | 8,679 | 0,294 | 5,429 | 331,8 | 1,140 |
| 50.000 | Fila a fila | 59,537 | 58,421 | 1,069 | 51,194 | 112,3 | 18,750 |
| 50.000 | Lotes | 55,300 | 54,203 | 4,098 | 25,529 | 620,8 | 4,546 |
| 100.000 | Fila a fila | 144,384 | 143,653 | 2,063 | 122,031 | 370,8 | 37,218 |
| 100.000 | Lotes | 42,275 | 41,034 | 1,024 | 33,189 | 649,7 | 4,765 |
| 200.000 | Fila a fila | 175,936 | 172,404 | 2,717 | 149,053 | 485,5 | 63,453 |
| 200.000 | Lotes | 46,915 | 45,249 | 0,766 | 41,067 | 592,4 | 4,562 |
| 300.000 | Fila a fila | Timeout a 201,456 | — | — | — | — | — |
| 300.000 | Lotes | Timeout a 200,580 | — | — | — | — | — |

En los seis ensayos se recibieron e insertaron todas las filas dentro de su transacción de prueba, con cero duplicados y cero rechazados. Los CSV ocuparon 697.819, 3.577.819 y 7.177.819 bytes. Las solicitudes SOAP ocuparon aproximadamente 0,93, 4,77 y 9,57 MB. A 100.000 filas, los lotes redujeron el tiempo SOAP observado un 70,7 % y mostraron un heap muestreado mayor. La serie incluye variabilidad visible a 50.000 filas. Los tiempos y los máximos de heap se registraron en una JVM compartida a lo largo de ejecuciones sucesivas.

Los ensayos a 200.000 filas se ejecutaron en una JVM nueva. El CSV ocupó 14.577.819 bytes y el SOAP de entrada cerca de 19,44 MB. Ambos modos procesaron todas las filas, con cero duplicados y cero rechazados. La línea base consumió 172,404 s de los 180 s disponibles. El muestreo del proceso de pruebas con `Get-Process` cada 15 s observó una memoria residente máxima de 678,6 MiB durante esta serie.

El primer tamaño ensayado con timeout fue 300.000 filas en ambos modos. El CSV ocupó 21.977.819 bytes y cada solicitud SOAP cerca de 29,30 MB. El cliente agotó el plazo HTTP sin recibir los sobres de respuesta, por lo que los tiempos del servidor y el número de filas alcanzadas quedaron sin medir para estos dos intentos. En este equipo la capacidad verificada fue de 200.000 filas y el primer tamaño fallido fue de 300.000.

## Pruebas

```powershell
mvn test
mvn "-Dtest=ConductorExternoServiceTest,IntegracionConductoresPostgresTest" "-Dtrucktrack.soap.it=true" test
mvn "-Dtest=IntegracionConductoresPostgresTest" "-Dtrucktrack.soap.it=true" "-Dtrucktrack.soap.carga=true" test
npm.cmd --prefix frontend run build
```

La prueba de PostgreSQL crea un esquema aleatorio con el DDL del módulo y elimina ese esquema de prueba al terminar. Usa `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD` para dirigirla a una base de pruebas. Verifica las seis operaciones por HTTP, el WSDL, la reversión, los duplicados y los fallos. La prueba de carga imprime la serie de mediciones con prefijo `CARGA`.

Para probar otros tamaños, añade por ejemplo `"-Dtrucktrack.soap.tamanos=200000"` al último comando Maven.

## Sobres de ejemplo

Enviar [el lote de ejemplo](soap/enviarLote.xml) y después [la consulta](soap/consultarCarga.xml) al endpoint SOAP. En Insomnia usar la variable privada `token_soap` en el cuerpo y como Bearer. Asignar a `carga_id` el valor recibido. El segundo registro contiene una cédula incorrecta deliberadamente.

## Resultado de control del lote mixto

En el esquema temporal de integración se enviaron 50 solicitudes SOAP de 1.000 filas. El cliente Java obtuvo 49.000 altas, 250 duplicados y 750 rechazos. La prueba comprobó además que el total de incidencias devueltas fue 1.000. Las filas de prueba se eliminan al retirar el esquema.

## Verificar las nuevas operaciones

```powershell
node --test frontend/simulador-externo/soap.test.js
npm.cmd --prefix frontend run build:simulador
mvn "-Dtrucktrack.soap.it=true" "-Dtrucktrack.lotes.it=true" test
```

La última orden usa un esquema PostgreSQL temporal para las pruebas SOAP. Incluye el CSV de 50.000 filas mediante el cliente Java de pruebas. Los ensayos de rendimiento históricos de archivo completo documentados arriba corresponden a otro flujo y no miden el simulador de React.
