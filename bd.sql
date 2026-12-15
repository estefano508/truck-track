-- Truck Track | Solo para una base nueva de demostración con PostGIS y pgcrypto.
BEGIN;
-- Detenerse antes de insertar datos de muestra en un esquema con tablas.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema()
            AND table_name IN ('usuarios','conductores','viajes','cargas_combustible','alertas_ruta',
            'alertas_ecu911_simuladas','accidentes_viales','conductores_externos','cargas_importacion',
            'detalle_carga_importacion')) THEN
        RAISE EXCEPTION 'Use un esquema nuevo para la demostración';
    END IF;
END $$;
CREATE TABLE IF NOT EXISTS conductores (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    placa VARCHAR(10)  NOT NULL UNIQUE,
    conductor VARCHAR(120) NOT NULL,
    ruta VARCHAR(150) NOT NULL,
    estado VARCHAR(20)  NOT NULL DEFAULT 'Activo' CHECK (estado IN ('Activo','Inactivo')),
    CONSTRAINT validar_conductores CHECK (placa ~ '^[A-Z]{3}-[0-9]{3,4}$' AND btrim(conductor) <> '' AND btrim(ruta) <> '')
);

CREATE TABLE IF NOT EXISTS usuarios (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    nombre_completo VARCHAR(120) NOT NULL,
    rol VARCHAR(30) NOT NULL CHECK (rol IN ('ADMIN','CONDUCTOR')),
    correo VARCHAR(254),
    cedula VARCHAR(10),
    CONSTRAINT validar_usuarios CHECK (btrim(username) <> '' AND btrim(nombre_completo) <> '' AND (correo IS NULL OR correo ~ '^[^ @]+@[^ @]+$') AND (cedula IS NULL OR cedula ~ '^(0[1-9]|1[0-9]|2[0-4])[0-5][0-9]{7}$'))
);

ALTER TABLE usuarios
    ADD COLUMN IF NOT EXISTS correo VARCHAR(254);

ALTER TABLE usuarios
    ADD COLUMN IF NOT EXISTS cedula VARCHAR(10);

CREATE UNIQUE INDEX IF NOT EXISTS idx_usuarios_correo
    ON usuarios (correo);

CREATE UNIQUE INDEX IF NOT EXISTS idx_usuarios_cedula
    ON usuarios (cedula);

ALTER TABLE usuarios
    ADD COLUMN IF NOT EXISTS rol VARCHAR(30) NOT NULL DEFAULT 'CONDUCTOR';

-- La cuenta inicial se crea con BCrypt desde el entorno.

UPDATE usuarios SET rol = 'CONDUCTOR' WHERE UPPER(rol) = 'VENDEDOR';

CREATE TABLE IF NOT EXISTS viajes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conductor_username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    conductor_nombre VARCHAR(120) NOT NULL,
    origen VARCHAR(300) NOT NULL,
    destino VARCHAR(300) NOT NULL,
    distancia_prevista_km NUMERIC(10, 2) NOT NULL CHECK (distancia_prevista_km > 0),
    combustible_previsto_litros NUMERIC(10, 2) NOT NULL CHECK (combustible_previsto_litros > 0),
    kilometraje_inicio NUMERIC(12, 2) NOT NULL CHECK (kilometraje_inicio >= 0),
    foto_inicio TEXT,
    carga_descripcion VARCHAR(500) NOT NULL,
    destinatario_nombre VARCHAR(120) NOT NULL,
    destinatario_telefono VARCHAR(40) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'EN_CURSO' CHECK (estado IN ('EN_CURSO','COMPLETADO')),
    kilometraje_final NUMERIC(12, 2),
    kilometraje_real NUMERIC(12, 2),
    foto_final TEXT,
    fecha_inicio TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_final TIMESTAMP,
    CHECK (kilometraje_final >= kilometraje_inicio),
    CHECK (fecha_final >= fecha_inicio),
    CONSTRAINT validar_viajes CHECK (btrim(origen) <> '' AND btrim(destino) <> '' AND lower(btrim(origen)) <> lower(btrim(destino))
        AND btrim(carga_descripcion) <> '' AND btrim(destinatario_nombre) <> ''
        AND btrim(destinatario_telefono) ~ '^[+]?[0-9 ()-]+$'
        AND length(regexp_replace(destinatario_telefono, '[^0-9]', '', 'g')) BETWEEN 7 AND 15)
);

CREATE TABLE IF NOT EXISTS cargas_combustible (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id BIGINT NOT NULL REFERENCES viajes(id) ON DELETE CASCADE,
    litros NUMERIC(10, 2) NOT NULL CHECK (litros > 0),
    precio NUMERIC(10, 2) NOT NULL CHECK (precio > 0),
    factura TEXT,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS alertas_ruta (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id BIGINT NOT NULL REFERENCES viajes(id) ON DELETE CASCADE,
    conductor_username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    mensaje VARCHAR(300) NOT NULL,
    latitud NUMERIC(10, 7) CHECK (latitud BETWEEN -90 AND 90),
    longitud NUMERIC(10, 7) CHECK (longitud BETWEEN -180 AND 180),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS accidentes_viales (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo_externo VARCHAR(100) UNIQUE,
    ubicacion GEOMETRY(Point, 4326) NOT NULL,
    mes INTEGER,
    dia_semana INTEGER,
    franja_horaria INTEGER,
    codigo_canton VARCHAR(20),
    codigo_parroquia VARCHAR(20),
    zona INTEGER,
    tipo_siniestro INTEGER,
    causa_probable VARCHAR(20),
    fallecidos INTEGER NOT NULL DEFAULT 0,
    lesionados INTEGER NOT NULL DEFAULT 0,
    vehiculos JSONB,
    coordenada_corregida BOOLEAN NOT NULL DEFAULT FALSE,
    propiedades_originales JSONB
);

CREATE INDEX IF NOT EXISTS idx_accidentes_ubicacion
    ON accidentes_viales USING GIST (ubicacion);

CREATE INDEX IF NOT EXISTS idx_accidentes_ubicacion_geography
    ON accidentes_viales USING GIST ((ubicacion::geography));

CREATE TABLE IF NOT EXISTS alertas_ecu911_simuladas (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    mensaje VARCHAR(300) NOT NULL,
    latitud NUMERIC(10, 7) CHECK (latitud BETWEEN -90 AND 90),
    longitud NUMERIC(10, 7) CHECK (longitud BETWEEN -180 AND 180),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Las FK no crean su propio índice en PostgreSQL.
CREATE INDEX IF NOT EXISTS viajes_conductor ON viajes(conductor_username, fecha_inicio);
CREATE INDEX IF NOT EXISTS combustible_viaje ON cargas_combustible(viaje_id);
CREATE INDEX IF NOT EXISTS alertas_viaje ON alertas_ruta(viaje_id);
CREATE INDEX IF NOT EXISTS alertas_conductor ON alertas_ruta(conductor_username);
CREATE INDEX IF NOT EXISTS ecu911_usuario ON alertas_ecu911_simuladas(username);

-- La unicidad parcial también protege de dos altas simultáneas del mismo usuario.
CREATE UNIQUE INDEX IF NOT EXISTS viaje_activo_unico
    ON viajes(conductor_username) WHERE estado='EN_CURSO';
CREATE INDEX IF NOT EXISTS conductores_estado ON conductores(lower(estado), id);
CREATE INDEX IF NOT EXISTS conductores_placa_upper ON conductores(upper(placa));

-- Directorio externo y asignación de placas de prueba.
CREATE TABLE IF NOT EXISTS conductores_externos (
    clave BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id VARCHAR(80) NOT NULL UNIQUE,
    placa VARCHAR(10) NOT NULL UNIQUE,
    nombre VARCHAR(120) NOT NULL,
    apellido VARCHAR(120) NOT NULL,
    cedula VARCHAR(10) NOT NULL UNIQUE,
    correo VARCHAR(254) NOT NULL,
    CONSTRAINT validar_conductores_externos CHECK (btrim(nombre) <> '' AND btrim(apellido) <> '' AND correo ~ '^[^ @]+@[^ @]+$'
        AND cedula ~ '^(0[1-9]|1[0-9]|2[0-4])[0-5][0-9]{7}$'
        AND placa ~ '^[A-Z]{3}-[0-9]{3,4}$')
);

CREATE SEQUENCE IF NOT EXISTS placas_conductores_externos_prueba
    MINVALUE 0 MAXVALUE 6759999 START WITH 0 NO CYCLE;

-- Una cabecera por archivo permite acumular el resultado de varios lotes SOAP.
CREATE TABLE IF NOT EXISTS cargas_importacion (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sistema_origen VARCHAR(100) NOT NULL,
    archivo VARCHAR(255) NOT NULL,
    fecha_inicio TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_fin TIMESTAMP,
    estado VARCHAR(20) NOT NULL DEFAULT 'EN_PROCESO'
        CHECK (estado IN ('EN_PROCESO','COMPLETADA','FALLIDA')),
    total INTEGER NOT NULL CHECK (total >= 0),
    insertadas INTEGER NOT NULL DEFAULT 0 CHECK (insertadas >= 0),
    duplicadas INTEGER NOT NULL DEFAULT 0 CHECK (duplicadas >= 0),
    rechazadas INTEGER NOT NULL DEFAULT 0 CHECK (rechazadas >= 0),
    CHECK (fecha_fin >= fecha_inicio),
    CHECK (insertadas + duplicadas + rechazadas <= total),
    CHECK (estado <> 'COMPLETADA' OR (fecha_fin IS NOT NULL AND insertadas + duplicadas + rechazadas = total))
);

CREATE TABLE IF NOT EXISTS detalle_carga_importacion (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    carga_id BIGINT NOT NULL REFERENCES cargas_importacion(id),
    numero_linea INTEGER NOT NULL CHECK (numero_linea > 0),
    tipo_error VARCHAR(15) NOT NULL CHECK (tipo_error IN ('DUPLICADA','RECHAZADA')),
    mensaje VARCHAR(500) NOT NULL,
    UNIQUE(carga_id, numero_linea)
);
CREATE INDEX IF NOT EXISTS cargas_importacion_fecha ON cargas_importacion(fecha_inicio DESC);

-- Semilla exclusiva de demostración. Las cuentas no tienen contraseñas públicas.
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO usuarios(username,password_hash,nombre_completo,rol,correo)
SELECT 'demo' || n, crypt(gen_random_uuid()::text, gen_salt('bf', 10)), 'Conductor ' || n,
       'CONDUCTOR', 'demo' || n || '@example.test' FROM generate_series(1,5) n;

INSERT INTO conductores(placa,conductor,ruta,estado)
SELECT 'PAB-100' || n, 'Conductor ' || n, 'Quito - Ibarra', 'Activo' FROM generate_series(1,5) n;

INSERT INTO viajes(conductor_username,conductor_nombre,origen,destino,distancia_prevista_km,
    combustible_previsto_litros,kilometraje_inicio,carga_descripcion,destinatario_nombre,
    destinatario_telefono,estado,kilometraje_final,kilometraje_real,fecha_inicio,fecha_final)
SELECT username,nombre_completo,'Quito','Ibarra',115,15,1000,'Cajas','Bodega norte','0990000000',
       'COMPLETADO',1118,118, CURRENT_TIMESTAMP - interval '3 hours', CURRENT_TIMESTAMP
FROM usuarios WHERE username LIKE 'demo%';

INSERT INTO cargas_combustible(viaje_id, litros, precio)
SELECT id, 14, 18.50 FROM viajes;
INSERT INTO alertas_ruta(viaje_id,conductor_username,mensaje)
SELECT id,conductor_username,'Recorrido completado' FROM viajes;
INSERT INTO alertas_ecu911_simuladas(username,mensaje,latitud,longitud)
SELECT username,'Simulación académica',-0.18,-78.48 FROM usuarios WHERE username LIKE 'demo%';
INSERT INTO accidentes_viales(codigo_externo,ubicacion,mes)
SELECT 'DEMO-' || n, ST_SetSRID(ST_MakePoint(-78.48, -0.18 + n*0.001),4326), n FROM generate_series(1,5) n;
INSERT INTO conductores_externos(id,placa,nombre,apellido,cedula,correo)
SELECT 'DEMO-' || n,'GAB-200' || n,'Prueba','Externo',cedula,'externo' || n || '@example.test'
FROM unnest(ARRAY['1710034065','1710034073','1710034081','1710034099','1710034107']) WITH ORDINALITY AS t(cedula,n);

INSERT INTO cargas_importacion(sistema_origen,archivo,fecha_fin,estado,total,insertadas,rechazadas)
SELECT 'Simulador académico','demo-' || n || '.csv',CURRENT_TIMESTAMP,'COMPLETADA',2,1,1
FROM generate_series(1,5) n;
INSERT INTO detalle_carga_importacion(carga_id,numero_linea,tipo_error,mensaje)
SELECT id,3,'RECHAZADA','Correo vacío' FROM cargas_importacion;
COMMIT;
