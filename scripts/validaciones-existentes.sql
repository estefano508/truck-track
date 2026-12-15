-- Para instalaciones previas. NOT VALID conserva el historial y comprueba escrituras nuevas.
BEGIN;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='conductores'::regclass AND conname='validar_conductores') THEN
        ALTER TABLE conductores ADD CONSTRAINT validar_conductores CHECK (placa ~ '^[A-Z]{3}-[0-9]{3,4}$' AND btrim(conductor) <> '' AND btrim(ruta) <> '') NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='usuarios'::regclass AND conname='validar_usuarios') THEN
        ALTER TABLE usuarios ADD CONSTRAINT validar_usuarios CHECK (btrim(username) <> '' AND btrim(nombre_completo) <> '' AND (correo IS NULL OR correo ~ '^[^ @]+@[^ @]+$') AND (cedula IS NULL OR cedula ~ '^(0[1-9]|1[0-9]|2[0-4])[0-5][0-9]{7}$')) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='viajes'::regclass AND conname='validar_viajes') THEN
        ALTER TABLE viajes ADD CONSTRAINT validar_viajes CHECK (btrim(origen) <> '' AND btrim(destino) <> '' AND lower(btrim(origen)) <> lower(btrim(destino))
        AND btrim(carga_descripcion) <> '' AND btrim(destinatario_nombre) <> ''
        AND btrim(destinatario_telefono) ~ '^[+]?[0-9 ()-]+$'
        AND length(regexp_replace(destinatario_telefono, '[^0-9]', '', 'g')) BETWEEN 7 AND 15) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='conductores_externos'::regclass AND conname='validar_conductores_externos') THEN
        ALTER TABLE conductores_externos ADD CONSTRAINT validar_conductores_externos CHECK (btrim(nombre) <> '' AND btrim(apellido) <> '' AND correo ~ '^[^ @]+@[^ @]+$'
        AND cedula ~ '^(0[1-9]|1[0-9]|2[0-4])[0-5][0-9]{7}$'
        AND placa ~ '^[A-Z]{3}-[0-9]{3,4}$') NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid='cargas_combustible'::regclass AND conname='validar_cargas_combustible') THEN
        ALTER TABLE cargas_combustible ADD CONSTRAINT validar_cargas_combustible CHECK (litros > 0 AND precio > 0) NOT VALID;
    END IF;
END $$;
COMMIT;
