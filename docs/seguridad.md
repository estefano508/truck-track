# Acceso a Truck Track

Configura las variables en el entorno del proceso de Spring Boot. Evita guardarlas en Git.

- `TRUCKTRACK_JWT_SECRET` debe contener al menos 32 bytes aleatorios y mantenerse estable entre reinicios.
- `TRUCKTRACK_ADMIN_PASSWORD` se utiliza para crear el primer administrador o cambiar la clave del usuario admin al migrar la columna antigua. Usa al menos 12 caracteres y hasta 72 bytes.
- `TRUCKTRACK_VENDEDOR_PASSWORD` reemplaza la clave del vendedor de ejemplo si existe la cuenta con el correo original. Debe ser distinta de la del administrador y tener entre 12 caracteres y 72 bytes.

## Inicialización

Con `spring.sql.init.mode=always`, el primer arranque sobre el esquema anterior cambia password a password_hash y convierte las claves a BCrypt en una transacción. Haz una copia de respaldo antes de migrar. Las demás cuentas mantienen su clave. Tras la migración se pueden retirar las dos variables de contraseñas. Los cambios de IDENTITY y CHECK en CREATE TABLE solo aplican a tablas nuevas.

## Permisos

| Ruta | Público | CONDUCTOR | ADMIN |
|---|---|---|---|
| POST login y register | Sí | Sí | Sí |
| Perfil y cierre de sesión | No | Sí | Sí |
| Conductores e integración | No | No | Sí |
| Viajes y combustible | No | Lectura y cambios en viajes propios activos, consulta del historial | Solo consulta |
| Accidentes | No | Sí | Sí |

El login entrega token y perfil. El navegador guarda el JWT en sessionStorage y lo envía mediante Authorization Bearer. El filtro consulta el rol vigente. El token dura 30 minutos. Cerrar sesión borra la copia de la pestaña. Una copia previa sigue siendo válida hasta que expire. SOAP mantiene su autenticación independiente.
