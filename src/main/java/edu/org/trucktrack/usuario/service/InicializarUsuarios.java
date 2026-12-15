package edu.org.trucktrack.usuario.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "spring.sql.init.mode", havingValue = "always")
public class InicializarUsuarios implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final String inicial;
    private final String claveEjemplo;

    public InicializarUsuarios(JdbcTemplate jdbc, @Value("${TRUCKTRACK_ADMIN_PASSWORD:}") String inicial,
            @Value("${TRUCKTRACK_VENDEDOR_PASSWORD:}") String claveEjemplo) {
        this.claveEjemplo = claveEjemplo;
        this.jdbc = jdbc;
        this.inicial = inicial;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var bcrypt = new BCryptPasswordEncoder(12);
        // La columna antigua identifica la instalación previa. El cambio es atómico.
        boolean migrar = Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM information_schema.columns
                WHERE table_schema=current_schema() AND table_name='usuarios' AND column_name='password')
                """, Boolean.class));
        boolean crear = jdbc.queryForObject("SELECT count(*) FROM usuarios WHERE rol='ADMIN'", Long.class) == 0;
        if ((migrar || crear) && (inicial.isBlank() || inicial.length() < 12
                || inicial.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)) {
            throw new IllegalStateException("Configure TRUCKTRACK_ADMIN_PASSWORD (12 caracteres mínimo, 72 bytes máximo)");
        }
        if (migrar) {
            jdbc.execute("ALTER TABLE usuarios RENAME COLUMN password TO password_hash");
            var filas = jdbc.queryForList("SELECT username, password_hash, rol, correo FROM usuarios");
            for (var fila : filas) {
                String nombre = (String) fila.get("username");
                String clave = (String) fila.get("password_hash");
                // Se retiran las dos claves de ejemplo publicadas en el esquema anterior.
                if ("admin".equals(nombre) && "ADMIN".equals(fila.get("rol"))) clave = inicial;
                if ("vendedor".equals(nombre) && "vendedor@flotataxis.local".equals(fila.get("correo"))) {
                    if (claveEjemplo.isBlank() || claveEjemplo.length() < 12 || claveEjemplo.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72 || claveEjemplo.equals(inicial)) {
                        throw new IllegalStateException("Configure TRUCKTRACK_VENDEDOR_PASSWORD con una clave distinta de al menos 12 caracteres");
                    }
                    clave = claveEjemplo;
                }
                jdbc.update("UPDATE usuarios SET password_hash=? WHERE username=?", bcrypt.encode(clave), nombre);
            }
        }
        if (crear) {
            jdbc.update("""
                    INSERT INTO usuarios(username,password_hash,nombre_completo,rol)
                    VALUES ('admin', ?, 'Administrador', 'ADMIN')
                    """, bcrypt.encode(inicial));
        }
    }
}
