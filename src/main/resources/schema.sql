CREATE TABLE IF NOT EXISTS conductores (
    id BIGSERIAL PRIMARY KEY,
    placa VARCHAR(10)  NOT NULL UNIQUE,
    conductor VARCHAR(120) NOT NULL,
    ruta VARCHAR(150) NOT NULL,
    estado VARCHAR(20)  NOT NULL DEFAULT 'Activo'
);

CREATE TABLE IF NOT EXISTS usuarios (
    username VARCHAR(50) PRIMARY KEY,
    password VARCHAR(255) NOT NULL,
    nombre_completo VARCHAR(120) NOT NULL,
    rol VARCHAR(30) NOT NULL,
    correo VARCHAR(254),
    cedula VARCHAR(10)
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

INSERT INTO usuarios
    (username, password, nombre_completo, rol, correo)
VALUES
    ('admin', 'Admin123', 'Diego Yánez', 'ADMIN', 'admin@flotataxis.local'),
    ('vendedor', 'Venta123', 'Ana Guamán', 'CONDUCTOR', 'vendedor@flotataxis.local')
ON CONFLICT (username) DO NOTHING;

UPDATE usuarios SET rol = 'CONDUCTOR' WHERE UPPER(rol) = 'VENDEDOR';

CREATE TABLE IF NOT EXISTS viajes (
    id BIGSERIAL PRIMARY KEY,
    conductor_username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    conductor_nombre VARCHAR(120) NOT NULL,
    origen VARCHAR(300) NOT NULL,
    destino VARCHAR(300) NOT NULL,
    distancia_prevista_km NUMERIC(10, 2) NOT NULL,
    combustible_previsto_litros NUMERIC(10, 2) NOT NULL,
    kilometraje_inicio NUMERIC(12, 2) NOT NULL,
    foto_inicio TEXT,
    carga_descripcion VARCHAR(500) NOT NULL,
    destinatario_nombre VARCHAR(120) NOT NULL,
    destinatario_telefono VARCHAR(40) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'EN_CURSO',
    kilometraje_final NUMERIC(12, 2),
    kilometraje_real NUMERIC(12, 2),
    foto_final TEXT,
    fecha_inicio TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_final TIMESTAMP
);

CREATE TABLE IF NOT EXISTS cargas_combustible (
    id BIGSERIAL PRIMARY KEY,
    viaje_id BIGINT NOT NULL REFERENCES viajes(id) ON DELETE CASCADE,
    litros NUMERIC(10, 2) NOT NULL,
    precio NUMERIC(10, 2) NOT NULL,
    factura TEXT,
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS alertas_ruta (
    id BIGSERIAL PRIMARY KEY,
    viaje_id BIGINT NOT NULL REFERENCES viajes(id) ON DELETE CASCADE,
    conductor_username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    mensaje VARCHAR(300) NOT NULL,
    latitud NUMERIC(10, 7),
    longitud NUMERIC(10, 7),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS accidentes_viales (
    id BIGSERIAL PRIMARY KEY,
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
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL REFERENCES usuarios(username),
    mensaje VARCHAR(300) NOT NULL,
    latitud NUMERIC(10, 7),
    longitud NUMERIC(10, 7),
    fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
