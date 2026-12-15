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
