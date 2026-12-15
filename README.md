# Truck Track

Aplicación para administrar conductores, registrar viajes, entregas y combustible, y consultar siniestros históricos en una ruta. El simulador Andes Transporte permite importar conductores externos por SOAP y revisar el resultado de cada lote.

## Instalación local en Windows

Usa PowerShell con Git, JDK 25, Node.js 24 con npm y PostgreSQL con PostGIS y psql en el PATH. El proyecto incluye Maven Wrapper. La primera instalación requiere conexión a Internet.

### 1. Descargar y preparar el proyecto

```powershell
git clone https://github.com/estefano508/truck-track.git
Set-Location truck-track
java -version
node -v
psql --version
Copy-Item src/main/resources/application.properties.example src/main/resources/application.properties
npm.cmd --prefix frontend ci
```

Copia la plantilla solo en instalaciones nuevas. Git ignora el archivo de configuración local.

### 2. Crear la base de datos

Con PostgreSQL en ejecución, usa una cuenta con permisos para crear la base y habilitar extensiones.

```powershell
psql -U postgres -c 'CREATE DATABASE truck_track'
psql -U postgres -d truck_track -c 'CREATE EXTENSION IF NOT EXISTS postgis'
```

Spring ejecuta `schema.sql` y `conductores-integracion.sql` al arrancar e importa el GeoJSON incluido. Para empezar con datos de demostración, ejecuta el siguiente comando **antes del primer arranque**, solo en una base vacía con pgcrypto disponible.

```powershell
psql -U postgres -d truck_track -v ON_ERROR_STOP=1 -f bd.sql
```

Si ya tienes una base, respáldala y revisa las guías de [migración de usuarios](docs/seguridad.md) y [viajes](docs/operaciones.md). Usa su nombre en la URL del siguiente paso.

### 3. Iniciar el servidor en la primera terminal

Desde la raíz, configura las variables en la misma sesión que ejecutará Spring. La URL explícita usa la base `truck_track` creada arriba y tiene prioridad sobre la plantilla.

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:postgresql://localhost:5432/truck_track'
$env:SPRING_DATASOURCE_USERNAME = 'postgres'
$env:SPRING_DATASOURCE_PASSWORD = (Get-Credential -UserName postgres -Message 'Contraseña de PostgreSQL').GetNetworkCredential().Password
$env:TRUCKTRACK_ADMIN_PASSWORD = (Get-Credential -UserName admin -Message 'Clave inicial de 12 a 72 caracteres ASCII').GetNetworkCredential().Password

# Genera dos secretos independientes para la sesión local.
function New-TruckTrackSecret {
    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($bytes)
}
$env:TRUCKTRACK_JWT_SECRET = New-TruckTrackSecret
$env:TRUCKTRACK_SOAP_TOKEN = New-TruckTrackSecret
# Copia la credencial para pegarla en el simulador y limpia el portapapeles después.
Set-Clipboard -Value $env:TRUCKTRACK_SOAP_TOKEN
.\mvnw.cmd spring-boot:run
```

Guarda los secretos en un gestor local para reutilizarlos al abrir otra terminal. Generar otros invalida las sesiones JWT y cambia la credencial del simulador. La contraseña inicial crea la cuenta `admin` cuando no hay administrador. Para migrar el vendedor antiguo consulta [Seguridad](docs/seguridad.md).

Comprueba que el [contrato SOAP de conductores](http://localhost:8080/ws/conductores.wsdl) devuelve XML.

### 4. Abrir Truck Track en la segunda terminal

Desde la raíz, ejecuta `npm.cmd --prefix frontend run dev` y abre [Truck Track](http://localhost:5173). Ingresa como `admin` con la clave inicial o registra un conductor para probar viajes.

Para los mapas, copia `frontend/.env.example` a `frontend/.env.local`, configura `VITE_GOOGLE_MAPS_API_KEY` y reinicia Vite. Habilita Maps JavaScript API, Routes API y Places API (New). Restringe la clave al origen local y a esas API. Consulta la [guía del panel](frontend/README.md).

### 5. Probar la integración SOAP en una tercera terminal

Ejecuta `npm.cmd --prefix frontend run simulador` desde la raíz. En [Andes Transporte](http://localhost:5174), introduce el valor de `TRUCKTRACK_SOAP_TOKEN`, selecciona [el CSV de prueba](datos/conductores_10000.csv) y envía lotes de 1.000 filas. Esta operación guarda datos en la base configurada. Como administrador, abre **Conductores → Integración SOAP → Historial de cargas externas** y actualiza el listado.

Para detener cada proceso pulsa Ctrl+C en su terminal. En los siguientes arranques reutiliza la configuración y repite los comandos de ejecución de los pasos 3 a 5.

## Pruebas y documentación

Ejecuta las pruebas desde la raíz con una base local de pruebas y las variables del servidor configuradas.

```powershell
.\mvnw.cmd test
npm.cmd --prefix frontend test
npm.cmd --prefix frontend run lint
npm.cmd --prefix frontend run build
npm.cmd --prefix frontend run build:simulador
```

- [Modelo entidad-relación](docs/modelo-er.pdf) y [validaciones](docs/validaciones.md)
- [Contrato, ejemplos y autenticación SOAP](docs/integracion-conductores-soap.md)
- [Informe de saturación](docs/informe-saturacion.pdf) y [procedimiento para reproducirlo](docs/saturacion/README.md)
- [Uso de inteligencia artificial](IA.md)
