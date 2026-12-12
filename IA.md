# IA.md – Truck Track

## Uso de inteligencia artificial

Durante el desarrollo de Truck Track se utilizaron herramientas de inteligencia artificial como apoyo para la generación de código, resolución de errores, integración de servicios y optimización de la aplicación.

## Herramientas utilizadas

| Inteligencia artificial | Versión | Uso |
|---|---|---|
| ChatGPT | GPT-6 / GPT-6.2 | Consultas técnicas, generación de código SQL, resolución de errores y planificación. |
| GitHub Copilot | Copilot Fusion Standart | Generación, modificación e integración de código en el proyecto. |

## Resumen de los prompts utilizados

Durante el desarrollo de Truck Track se utilizaron prompts orientados a las siguientes tareas:

- **Backend:** generación de controladores, servicios, repositorios y operaciones CRUD aplicando principios SOLID.
- **Frontend:** desarrollo de interfaces en React e integración con Google Maps.
- **Base de datos:** creación de tablas en PostgreSQL y generación de 10.000 registros ficticios mediante `generate_series()`.
- **Servicios SOAP y REST:** implementación de servicios web y simulación de comunicación con una empresa de transporte externa.
- **Análisis geográfico:** importación de archivos GeoJSON mediante PostGIS y análisis de zonas de riesgo vial.
- **Seguridad:** validación de datos, control de acceso y protección de claves API.
- **Alertas:** implementación de un sistema simulado de emergencias para el ECU 911.
- **Corrección de errores:** análisis, depuración y optimización del código generado.

Los prompts se ajustaron progresivamente según los requisitos del proyecto y los errores encontrados durante el desarrollo.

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
- Separación de bases de datos para la simulación de servicios SOAP.
- Uso de datos sintéticos para proteger la información personal.

## Conclusión

La inteligencia artificial facilitó el desarrollo de Truck Track, reduciendo el tiempo de programación y ayudando a resolver problemas técnicos. Sin embargo, su uso requiere supervisión, validación y comprensión del código generado para garantizar la seguridad y el correcto funcionamiento del sistema.