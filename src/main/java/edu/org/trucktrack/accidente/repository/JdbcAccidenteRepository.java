package edu.org.trucktrack.accidente.repository;

import edu.org.trucktrack.accidente.dto.AccidenteDTO;
import edu.org.trucktrack.accidente.dto.EstadisticasDTO;
import edu.org.trucktrack.accidente.dto.ZonaRiesgoDTO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class JdbcAccidenteRepository implements AccidenteRepository {
    private final JdbcTemplate jdbc;

    public JdbcAccidenteRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String SELECT_ACCIDENTE = """
            SELECT codigo_externo, mes, dia_semana, franja_horaria, codigo_canton,
                   codigo_parroquia, zona, tipo_siniestro, causa_probable, fallecidos,
                   lesionados, ST_Y(ubicacion) latitud, ST_X(ubicacion) longitud
            FROM accidentes_viales
            """;

    @Override
    public List<AccidenteDTO> findAll() {
        return jdbc.query(SELECT_ACCIDENTE + " ORDER BY codigo_externo",
                (rs, row) -> mapAccidente(rs));
    }

    @Override
    public List<AccidenteDTO> findByZona(int zona) {
        return jdbc.query(SELECT_ACCIDENTE + " WHERE zona = ? ORDER BY codigo_externo",
                (rs, row) -> mapAccidente(rs), zona);
    }

    @Override
    // Consulta la distancia en metros con PostGIS.
    public List<AccidenteDTO> findNear(double latitud, double longitud, double radioMetros) {
        return jdbc.query(SELECT_ACCIDENTE + """
                WHERE ST_DWithin(ubicacion::geography,
                                 ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?)
                ORDER BY ST_Distance(ubicacion::geography,
                                     ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography)
                """, (rs, row) -> mapAccidente(rs),
                longitud, latitud, radioMetros, longitud, latitud);
    }

    @Override
    public List<AccidenteDTO> findNearRoute(String wktLinea, double distanciaMetros) {
        return jdbc.query(SELECT_ACCIDENTE + """
                WHERE ST_DWithin(ubicacion::geography,
                                 ST_GeomFromText(?, 4326)::geography, ?)
                ORDER BY ST_Distance(ubicacion::geography,
                                     ST_GeomFromText(?, 4326)::geography)
                """, (rs, row) -> mapAccidente(rs), wktLinea, distanciaMetros, wktLinea);
    }

    @Override
    // Agrupa los siniestros cercanos al corredor para identificar concentraciones.
    public List<ZonaRiesgoDTO> findRiskZonesNearRoute(String wktLinea, double distanciaMetros) {
        return jdbc.query("""
                WITH cercanos AS (
                    SELECT ST_SnapToGrid(ST_Transform(ubicacion, 3857), 1000) AS centro,
                           fallecidos, lesionados
                    FROM accidentes_viales
                    WHERE ST_DWithin(ubicacion::geography,
                                     ST_GeomFromText(?, 4326)::geography, ?)
                )
                SELECT ST_Y(ST_Transform(centro, 4326)) latitud,
                       ST_X(ST_Transform(centro, 4326)) longitud,
                       COUNT(*)::int cantidad,
                       COALESCE(SUM(fallecidos), 0)::int fallecidos,
                       COALESCE(SUM(lesionados), 0)::int lesionados
                FROM cercanos GROUP BY centro
                HAVING COUNT(*) >= 2
                ORDER BY COUNT(*) DESC
                """, (rs, row) -> new ZonaRiesgoDTO(
                        rs.getDouble("longitud"), rs.getDouble("latitud"),
                        rs.getInt("cantidad"), rs.getInt("fallecidos"),
                        rs.getInt("lesionados"),
                        rs.getInt("cantidad") >= 10 ? "ALTO"
                                : rs.getInt("cantidad") >= 5 ? "MEDIO" : "BAJO"),
                wktLinea, distanciaMetros);
    }

    @Override
    public int count() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM accidentes_viales", Integer.class);
    }

    @Override
    public EstadisticasDTO estadisticas() {
        return jdbc.queryForObject("""
                SELECT COUNT(*)::int total,
                       COALESCE(SUM(fallecidos), 0)::bigint fallecidos,
                       COALESCE(SUM(lesionados), 0)::bigint lesionados
                FROM accidentes_viales
                """, (rs, row) -> new EstadisticasDTO(rs.getInt("total"),
                rs.getLong("fallecidos"), rs.getLong("lesionados"),
                "Datos históricos; no son predicciones en tiempo real."));
    }

    private AccidenteDTO mapAccidente(ResultSet rs) throws SQLException {
        return new AccidenteDTO(rs.getString("codigo_externo"), rs.getDouble("longitud"),
                rs.getDouble("latitud"), getNullableInt(rs, "mes"),
                getNullableInt(rs, "dia_semana"), getNullableInt(rs, "franja_horaria"),
                rs.getString("codigo_canton"), rs.getString("codigo_parroquia"),
                getNullableInt(rs, "zona"), getNullableInt(rs, "tipo_siniestro"),
                rs.getString("causa_probable"), rs.getInt("fallecidos"), rs.getInt("lesionados"));
    }

    private Integer getNullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }
}
