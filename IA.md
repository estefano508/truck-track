# IA.md – Truck Track

## Uso de inteligencia artificial

Durante el desarrollo de Truck Track se utilizaron herramientas de inteligencia artificial como apoyo para la generación de código, resolución de errores, integración de servicios y optimización de la aplicación.

## Herramientas utilizadas

| Inteligencia artificial | Versión | Uso |
|---|---|---|
| ChatGPT | GPT-6 / GPT-6.2 | Consultas técnicas, generación de código SQL, resolución de errores y planificación. |
| GitHub Copilot | Versión sin verificar | Generación, modificación e integración de código en el proyecto. |

## Prompts técnicos reformulados

Estas versiones sintetizan las solicitudes de desarrollo y sus criterios de aceptación. La redacción se adaptó para documentar el trabajo y puede diferir de los mensajes originales.

### 1. Evaluación de requisitos

> Compara la presentación de Lenguaje de Programación 2 con el repositorio de Truck Track. Identifica los requisitos completos, parciales y pendientes. Para cada hallazgo, cita los archivos relevantes y propone una prueba que permita verificar su cumplimiento.

### 2. Arquitectura e integración SOAP

> Reorganiza el módulo de integración por responsabilidades. Separa configuración, transporte SOAP, controladores REST, modelos, DTO, servicios y repositorios. Aplica los principios SOLID, conserva el contrato WSDL y añade comentarios que expliquen las decisiones de diseño. Verifica el envío de lotes y la consulta de cargas con datos sintéticos.

### 3. Persistencia y calidad de datos

> Genera 10.000 registros ficticios en PostgreSQL con generate_series(). Garantiza la unicidad de las placas y comprueba los duplicados mediante consultas de control. Para las pruebas de importación prepara un archivo independiente con errores intencionales y documenta los resultados esperados.

### 4. Seguridad y validación

> Revisa el registro, el inicio de sesión y la autorización de los roles ADMIN y CONDUCTOR. Comprueba el almacenamiento de contraseñas con BCrypt, la expiración del JWT y el acceso a viajes de otros usuarios. Mantén las credenciales fuera del repositorio y verifica las validaciones tanto en React como en Spring Boot.

### 5. Operaciones y análisis geográfico

> Integra la planificación de rutas en React con Google Maps. Importa los siniestros históricos desde GeoJSON a PostGIS sin duplicar eventos. Comprueba las consultas por proximidad y señala claramente que las alertas ECU 911 son simulaciones locales.

### 6. Rendimiento y evidencia

> Compara el envío individual de 10.000 filas con lotes de 100 y 1.000. Usa el tamaño más rápido para procesar 50.000 filas mixtas y tres cargas simultáneas. Registra tiempos, rendimiento, incidencias y uso de conexiones. Compara la búsqueda por cédula con y sin índice mediante EXPLAIN ANALYZE y resume las limitaciones de la medición.

Los resultados se pueden contrastar con el [informe de saturación](docs/informe-saturacion.pdf), las [mediciones](docs/saturacion/README.md) y las [pruebas del backend](src/test/java/edu/org/trucktrack).

## Malas prácticas identificadas

- Generación de código sin verificar su funcionamiento.
- Duplicación de placas durante la inserción masiva de registros.
- Exposición potencial de claves de API y credenciales.
- Generación de código sin considerar completamente la estructura existente.
- Dependencia excesiva de la inteligencia artificial.

## Soluciones implementadas

- Revisión del código generado y corrección de errores.
- Generación de 10.000 registros ficticios mediante `generate_series()` de PostgreSQL, utilizando placas únicas.
- Configuración de variables de entorno y restricciones para las claves de Google Maps.
- Aplicación de arquitectura en capas y principios SOLID.
- Pruebas de endpoints REST mediante Insomnia.
- Uso de un esquema temporal de PostgreSQL para aislar las pruebas de saturación SOAP.
- Uso de datos sintéticos para proteger la información personal.

## Conclusión

La inteligencia artificial facilitó el desarrollo de Truck Track, reduciendo el tiempo de programación y ayudando a resolver problemas técnicos. Sin embargo, su uso requiere supervisión, validación y comprensión del código generado para garantizar la seguridad y el correcto funcionamiento del sistema.