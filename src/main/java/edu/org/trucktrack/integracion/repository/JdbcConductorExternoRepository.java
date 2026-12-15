package edu.org.trucktrack.integracion.repository;

import edu.org.trucktrack.integracion.model.ConductorExterno;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcConductorExternoRepository implements ConductorExternoRepository {
    private static final String COLUMNAS = "id, placa, nombre, apellido, cedula, correo";
    private static final String INSERT = "INSERT INTO conductores_externos (" + COLUMNAS
            + ") VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING";
    private static final String WHERE = " WHERE (strpos(lower(nombre), lower(?)) > 0 OR ? = '')"
            + " AND (strpos(lower(apellido), lower(?)) > 0 OR ? = '')"
            + " AND (strpos(cedula, ?) > 0 OR ? = '')"
            + " AND (strpos(placa, upper(?)) > 0 OR ? = '')";
    private static final RowMapper<ConductorExterno> MAPEAR = (r, n) -> new ConductorExterno(
            r.getString("id"), r.getString("placa"), r.getString("nombre"),
            r.getString("apellido"), r.getString("cedula"), r.getString("correo"));
    private final JdbcTemplate jdbc;

    public JdbcConductorExternoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Las restricciones de PostgreSQL arbitran duplicados incluso entre solicitudes concurrentes.
    public int insertar(ConductorExterno c) {
        return jdbc.update(INSERT, argumentos(c));
    }

    // Solo ante un conflicto de alta individual se averigua qué claves debe corregir el usuario.
    @Override
    public List<String> clavesDuplicadas(ConductorExterno c) {
        return jdbc.query("""
                SELECT 'id' WHERE EXISTS (SELECT FROM conductores_externos WHERE id=?)
                UNION ALL SELECT 'cedula' WHERE EXISTS (SELECT FROM conductores_externos WHERE cedula=?)
                UNION ALL SELECT 'placa' WHERE EXISTS (SELECT FROM conductores_externos WHERE placa=?)
                """, (rs, n) -> rs.getString(1), c.id(), c.cedula(), c.placa());
    }

    public int[] insertarPorFila(List<ConductorExterno> conductores) {
        if (conductores.isEmpty()) return new int[0];
        return jdbc.batchUpdate(INSERT, conductores.stream().map(JdbcConductorExternoRepository::argumentos).toList());
    }

    public int insertarLote(List<ConductorExterno> conductores) {
        return java.util.Arrays.stream(insertarPorFila(conductores))
                .map(resultado -> {
                    if (resultado < 0) throw new IllegalStateException("PostgreSQL no informó el resultado por fila");
                    return resultado;
                }).sum();
    }

    private static Object[] argumentos(ConductorExterno c) {
        return new Object[]{c.id(), c.placa(), c.nombre(), c.apellido(), c.cedula(), c.correo()};
    }

    // Usa el mismo predicado para la tabla paginada y su conteo.
    public List<ConductorExterno> listar(String nombre, String apellido, String cedula, String placa, int pagina, int limite) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM conductores_externos" + WHERE
                + " ORDER BY id LIMIT ? OFFSET ?", MAPEAR,
                nombre, nombre, apellido, apellido, cedula, cedula, placa, placa, limite, (long) pagina * limite);
    }

    public long contar(String nombre, String apellido, String cedula, String placa) {
        return jdbc.queryForObject("SELECT count(*) FROM conductores_externos" + WHERE, Long.class,
                nombre, nombre, apellido, apellido, cedula, cedula, placa, placa);
    }

    public List<ConductorExterno> buscar(String cedula, String placa) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM conductores_externos WHERE cedula = ? OR placa = ?",
                MAPEAR, cedula, placa);
    }

    // La secuencia asigna placas de prueba sin carreras entre importaciones.
    public String placaPrueba(java.util.Set<String> placasPendientes) {
        while (true) {
            long valor = jdbc.queryForObject("SELECT nextval('placas_conductores_externos_prueba')", Long.class);
            String placa = "P" + (char) ('A' + valor / 260000) + (char) ('A' + valor / 10000 % 26)
                    + "-" + String.format(java.util.Locale.ROOT, "%04d", valor % 10000);
            if (!placasPendientes.contains(placa) && !Boolean.TRUE.equals(jdbc.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM conductores_externos WHERE placa = ?)", Boolean.class, placa))) {
                return placa;
            }
        }
    }
}
