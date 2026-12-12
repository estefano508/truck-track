-- Directorio externo y asignación de placas de prueba.
CREATE TABLE IF NOT EXISTS conductores_externos (
    id VARCHAR(80) PRIMARY KEY,
    placa VARCHAR(10) NOT NULL UNIQUE,
    nombre VARCHAR(120) NOT NULL,
    apellido VARCHAR(120) NOT NULL,
    cedula VARCHAR(10) NOT NULL UNIQUE,
    correo VARCHAR(254) NOT NULL
);

CREATE SEQUENCE IF NOT EXISTS placas_conductores_externos_prueba
    MINVALUE 0 MAXVALUE 6759999 START WITH 0 NO CYCLE;
