# Validaciones de Truck Track

## Cómo demostrar las tres barreras

1. Entrar a Registro y escribir dos contraseñas diferentes. El mensaje aparece junto a la confirmación y Registrarme queda desactivado. Una contraseña puede tener hasta 72 bytes UTF-8 por el límite de BCrypt.
2. Con una cuenta ADMIN, escribir en Conductores una placa ya registrada. Después de 350 ms se consulta la API. Al editar el mismo conductor se admite conservar su placa. Si la consulta previa falla, el alta sigue protegida por el servidor y el índice único.
3. Enviar desde Insomnia un POST a `/api/conductores` con Bearer de administrador, Content-Type application/json y cuerpo `{}`. El estado es 400 y el objeto campos identifica placa, conductor, ruta y estado. Una placa repetida en un alta válida devuelve 409.
4. En Viajes probar un importe con tres decimales, un teléfono con letras o un odómetro inferior al inicial. El precio es el total pagado. Las facturas son opcionales. Las fotos de inicio y de cierre son obligatorias y el límite individual es 2 MiB.
5. En el simulador seleccionar un archivo vacío o un lote de 1.001 filas. Para probar la validación del servidor usar el CSV mixto con un lote válido. Los registros rechazados conservan su número de línea en el historial.
6. En una base de pruebas intentar insertar una placa inválida directamente en conductores. La prueba ViajePostgresTest demuestra el rechazo de PostgreSQL en un esquema temporal.

## Código de referencia

- [Reglas de Zod](../frontend/src/validacion/esquemas.js) y [manejo común de errores](../frontend/src/validacion/useFormulario.jsx).
- [Excepción por campo](../src/main/java/edu/org/trucktrack/validacion/service/CamposInvalidos.java) y [pruebas de servlets](../src/test/java/edu/org/trucktrack/validacion/service/FormulariosTest.java).
- [Esquema de demostración](../bd.sql) para bases vacías. En una instalación previa con las tablas ya creadas, respaldar y revisar [la actualización de restricciones](../scripts/validaciones-existentes.sql). Se ejecuta en pgAdmin o psql sobre el esquema de la aplicación. NOT VALID evita revisar las filas históricas de inmediato y aplica las restricciones a las nuevas escrituras.

## Pruebas

Desde la raíz, ejecutar las compilaciones antes de la prueba en navegador. La prueba usa Edge en modo invisible y simula las respuestas HTTP sin crear cuentas. Los servidores temporales usan los puertos 4273 y 4274.

```powershell
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend run build:simulador
npm.cmd --prefix frontend run test:formularios
npm.cmd --prefix frontend run lint
mvn "-Dtrucktrack.viaje.it=true" "-Dtrucktrack.soap.it=true" test
```
