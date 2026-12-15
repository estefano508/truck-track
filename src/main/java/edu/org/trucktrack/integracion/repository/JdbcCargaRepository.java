package edu.org.trucktrack.integracion.repository;

import edu.org.trucktrack.integracion.dto.Carga;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcCargaRepository implements CargaRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<Carga> RESUMEN = (rs, n) -> new Carga(rs.getLong("id"),
            rs.getString("archivo"), rs.getString("sistema_origen"), rs.getTimestamp("fecha_inicio").toLocalDateTime(),
            rs.getString("estado"), rs.getInt("total"), rs.getInt("insertadas"),
            rs.getInt("duplicadas"), rs.getInt("rechazadas"));

    public JdbcCargaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public long iniciar(String archivo, int total) {
        return jdbc.queryForObject("""
                INSERT INTO cargas_importacion(sistema_origen, archivo, total)
                VALUES ('Andes Transporte', ?, ?) RETURNING id
                """, Long.class, archivo, total);
    }

    @Override
    public Carga obtener(long id, boolean bloquear) {
        // Serializa lotes de un mismo archivo sin bloquear las otras importaciones.
        return jdbc.query("SELECT * FROM cargas_importacion WHERE id=?" + (bloquear ? " FOR UPDATE" : ""),
                RESUMEN, id).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Carga inexistente"));
    }

    @Override
    public Carga avanzar(long id, int insertadas, int duplicadas, int rechazadas, boolean completa) {
        return jdbc.queryForObject("""
                UPDATE cargas_importacion SET insertadas=insertadas+?, duplicadas=duplicadas+?,
                rechazadas=rechazadas+?, estado=?, fecha_fin=CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END
                WHERE id=? RETURNING *
                """, RESUMEN, insertadas, duplicadas, rechazadas, completa ? "COMPLETADA" : "EN_PROCESO", completa, id);
    }

    @Override
    public void guardarErrores(long id, List<Carga.ErrorFila> errores) {
        if (!errores.isEmpty()) jdbc.batchUpdate("""
                INSERT INTO detalle_carga_importacion(carga_id,numero_linea,tipo_error,mensaje)
                VALUES (?,?,?,?)
                """, errores.stream().map(e -> new Object[]{id,e.linea(),e.tipo(),e.mensaje()}).toList());
    }

    @Override
    public List<Carga> listar(int pagina) {
        return jdbc.query("SELECT * FROM cargas_importacion ORDER BY id DESC LIMIT 20 OFFSET ?", RESUMEN, pagina*20L);
    }

    @Override
    public List<Carga.ErrorFila> errores(long id, int pagina) {
        return jdbc.query("""
                SELECT numero_linea,tipo_error,mensaje FROM detalle_carga_importacion
                WHERE carga_id=? ORDER BY numero_linea LIMIT 50 OFFSET ?
                """, (rs,n) -> new Carga.ErrorFila(rs.getInt(1),rs.getString(2),rs.getString(3)), id, pagina*50L);
    }
}
