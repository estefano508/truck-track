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
