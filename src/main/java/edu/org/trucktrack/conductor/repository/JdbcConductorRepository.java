package edu.org.trucktrack.conductor.repository;
import edu.org.trucktrack.conductor.model.Conductor;
import edu.org.trucktrack.conductor.service.ConductorDuplicadoException;

import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Guarda los conductores en PostgreSQL usando JDBC puro.
 * Reemplaza a InMemoryConductorRepository.
 */
@Repository
public class JdbcConductorRepository implements ConductorRepository {

    private static final String SELECT =
            "SELECT id, placa, conductor, ruta, estado FROM conductores";

    private final DataSource dataSource;
    public JdbcConductorRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // El conteo y la página comparten los filtros, sin cargar el directorio en memoria.
    @Override
    public Pagina listar(String placa, String ruta, String estado, int pagina, int limite) {
        String filtros = """
                 WHERE (?='' OR upper(placa)=upper(?))
                   AND strpos(lower(ruta),lower(?))>0
                   AND (?='' OR lower(estado)=lower(?))
                """;
        try (var c = dataSource.getConnection();
             var cuenta = c.prepareStatement("SELECT count(*) FROM conductores " + filtros);
             var lista = c.prepareStatement(SELECT + " " + filtros + " ORDER BY id LIMIT ? OFFSET ?")) {
            for (var ps : List.of(cuenta, lista)) {
                ps.setString(1, placa);
                ps.setString(2, placa);
                ps.setString(3, ruta);
                ps.setString(4, estado);
                ps.setString(5, estado);
            }
            lista.setInt(6, limite);
            lista.setLong(7, (long) pagina * limite);
            List<Conductor> filas = new ArrayList<>();
            try (var total = cuenta.executeQuery(); var rs = lista.executeQuery()) {
                total.next();
                while (rs.next()) filas.add(mapear(rs));
                return new Pagina(filas, total.getLong(1));
            }
        } catch (SQLException e) {
            throw new AccesoDatosException("No se pudo consultar el directorio", e);
        }
    }

    // R: buscar un conductor por ID
    @Override
    public Optional<Conductor> findById(Long id) {
        String sql = SELECT + " WHERE id = ?";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(mapear(rs))
                        : Optional.empty();
            }
        } catch (SQLException e) {
            throw new AccesoDatosException(
                    "No se pudo buscar el conductor " + id, e);
        }
    }

    // Comprobar si una placa ya existe
    @Override
    public boolean existsByPlaca(String placa) {
        String sql =
                "SELECT EXISTS (SELECT 1 FROM conductores WHERE placa = ?)";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, placa);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException(
                    "No se pudo verificar la placa", e);
        }
    }

    // Comprobar si otro conductor tiene esa placa
    @Override
    public boolean existsByPlacaAndIdNot(String placa, Long id) {
        String sql =
                "SELECT EXISTS (SELECT 1 FROM conductores "
                        + "WHERE placa = ? AND id <> ?)";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, placa);
            ps.setLong(2, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new AccesoDatosException(
                    "No se pudo verificar la placa", e);
        }
    }

    // C: insertar un conductor
    @Override
    public Conductor save(Conductor conductor) {
        String sql =
                "INSERT INTO conductores (placa, conductor, ruta, estado) "
                        + "VALUES (?, ?, ?, ?) RETURNING id";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, conductor.placa());
            ps.setString(2, conductor.conductor());
            ps.setString(3, conductor.ruta());
            ps.setString(4, conductor.estado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new Conductor(
                        rs.getLong(1),
                        conductor.placa(),
                        conductor.conductor(),
                        conductor.ruta(),
                        conductor.estado()
                );
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) throw new ConductorDuplicadoException("Placa ya registrada");
            throw new AccesoDatosException(
                    "No se pudo guardar el conductor", e);
        }
    }

    // U: actualizar un conductor PUT
    @Override
    public boolean update(Conductor conductor) {
        String sql =
                "UPDATE conductores SET placa = ?, conductor = ?, "
                        + "ruta = ?, estado = ? WHERE id = ?";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, conductor.placa());
            ps.setString(2, conductor.conductor());
            ps.setString(3, conductor.ruta());
            ps.setString(4, conductor.estado());
            ps.setLong(5, conductor.id());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) throw new ConductorDuplicadoException("Placa ya registrada");
            throw new AccesoDatosException(
                    "No se pudo actualizar el conductor "
                            + conductor.id(), e);
        }
    }

    // D: eliminar un conductor
    @Override
    public boolean deleteById(Long id) {
        String sql = "DELETE FROM conductores WHERE id = ?";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new AccesoDatosException(
                    "No se pudo eliminar el conductor " + id, e);
        }
    }

    // Convertir una fila de PostgreSQL en un objeto Conductor
    private Conductor mapear(ResultSet rs) throws SQLException {
        return new Conductor(
                rs.getLong("id"),
                rs.getString("placa"),
                rs.getString("conductor"),
                rs.getString("ruta"),
                rs.getString("estado")
        );
    }
}
