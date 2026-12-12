package edu.org.trucktrack.viaje.repository;

import edu.org.trucktrack.viaje.dto.AlertaRequest;
import edu.org.trucktrack.viaje.dto.CombustibleRequest;
import edu.org.trucktrack.viaje.dto.FinalizarViajeRequest;
import edu.org.trucktrack.viaje.dto.NotificacionResponse;
import edu.org.trucktrack.viaje.dto.ViajeRequest;
import edu.org.trucktrack.viaje.dto.ViajeResponse;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@Repository
public class JdbcViajeRepository implements ViajeRepository {
    private static final String SELECT_VIAJES = """
            SELECT v.id, v.conductor_username, v.conductor_nombre, v.origen, v.destino,
                   v.distancia_prevista_km, v.combustible_previsto_litros,
                   v.kilometraje_inicio, v.kilometraje_final, v.kilometraje_real,
                   v.carga_descripcion, v.destinatario_nombre, v.destinatario_telefono,
                   v.estado, v.fecha_inicio, v.fecha_final,
                   COALESCE(f.litros, 0) AS litros_cargados,
                   COALESCE(f.gasto, 0) AS gasto_combustible
            FROM viajes v
            LEFT JOIN (
                SELECT viaje_id, SUM(litros) AS litros, SUM(precio) AS gasto
                FROM cargas_combustible GROUP BY viaje_id
            ) f ON f.viaje_id = v.id
            """;

    private final DataSource dataSource;

    public JdbcViajeRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // Inserta la salida y recupera el viaje creado con sus valores iniciales.
    @Override
    public ViajeResponse crear(ViajeRequest datos, String username, String nombre) {
        String sql = """
                INSERT INTO viajes (conductor_username, conductor_nombre, origen, destino,
                    distancia_prevista_km, combustible_previsto_litros, kilometraje_inicio,
                    foto_inicio, carga_descripcion, destinatario_nombre, destinatario_telefono)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """;
        long id;
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, nombre);
            ps.setString(3, datos.origen());
            ps.setString(4, datos.destino());
            ps.setDouble(5, datos.distanciaPrevistaKm());
            ps.setDouble(6, datos.combustiblePrevistoLitros());
            ps.setDouble(7, datos.kilometrajeInicio());
            ps.setString(8, datos.fotoInicio());
            ps.setString(9, datos.cargaDescripcion());
            ps.setString(10, datos.destinatarioNombre());
            ps.setString(11, datos.destinatarioTelefono());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                id = rs.getLong("id");
            }
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudo crear el viaje", e);
        }
        return listar(username, false).stream()
                .filter(viaje -> viaje.id() == id)
                .findFirst().orElseThrow();
    }

    // Aplica la visibilidad por conductor al consultar el historial.
    @Override
    public List<ViajeResponse> listar(String username, boolean administrador) {
        String sql = SELECT_VIAJES + (administrador ? "" : " WHERE v.conductor_username = ?");
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            if (!administrador) ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                List<ViajeResponse> viajes = new ArrayList<>();
                while (rs.next()) viajes.add(mapearViaje(rs));
                return viajes;
            }
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudieron consultar los viajes", e);
        }
    }

    @Override
    public ViajeResponse finalizar(long id, FinalizarViajeRequest datos) {
        String sql = """
                UPDATE viajes SET kilometraje_final = ?, kilometraje_real = ? - kilometraje_inicio,
                    foto_final = ?, estado = 'COMPLETADO', fecha_final = CURRENT_TIMESTAMP
                WHERE id = ? AND estado = 'EN_CURSO'
                """;
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setDouble(1, datos.kilometrajeFinal());
            ps.setDouble(2, datos.kilometrajeFinal());
            ps.setString(3, datos.fotoFinal());
            ps.setLong(4, id);
            if (ps.executeUpdate() == 0) throw new IllegalArgumentException("Viaje no encontrado o ya finalizado");
            return obtenerPorId(conexion, id);
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudo finalizar el viaje", e);
        }
    }

    @Override
    public void registrarCombustible(long id, CombustibleRequest datos) {
        ejecutarActualizacion("""
                INSERT INTO cargas_combustible (viaje_id, litros, precio, factura)
                VALUES (?, ?, ?, ?)
                """, id, datos.litros(), datos.precio(), datos.factura());
    }

    @Override
    public void registrarAlerta(long id, String username, AlertaRequest datos) {
        ejecutarActualizacion("""
                INSERT INTO alertas_ruta (viaje_id, conductor_username, mensaje, latitud, longitud)
                VALUES (?, ?, ?, ?, ?)
                """, id, username, datos.mensaje(), datos.latitud(), datos.longitud());
    }

    @Override
    public void registrarNotificacion(long id, String username, String mensaje) {
        ejecutarActualizacion("""
                INSERT INTO alertas_ruta (viaje_id, conductor_username, mensaje)
                VALUES (?, ?, ?)
                """, id, username, mensaje);
    }

    @Override
    public List<NotificacionResponse> notificaciones(String username, boolean administrador) {
        String sql = """
                SELECT id, viaje_id, conductor_username, mensaje, latitud, longitud, fecha
                FROM alertas_ruta
                """ + (administrador ? "" : " WHERE conductor_username = ?") + " ORDER BY fecha DESC";
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            if (!administrador) ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                List<NotificacionResponse> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new NotificacionResponse(rs.getLong("id"), rs.getLong("viaje_id"),
                            rs.getString("conductor_username"), rs.getString("mensaje"),
                            decimalNullable(rs, "latitud"), decimalNullable(rs, "longitud"),
                            rs.getTimestamp("fecha").toLocalDateTime()));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudieron consultar las alertas", e);
        }
    }

    private void ejecutarActualizacion(String sql, Object... valores) {
        try (Connection conexion = dataSource.getConnection();
             PreparedStatement ps = conexion.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) ps.setObject(i + 1, valores[i]);
            if (ps.executeUpdate() == 0) throw new IllegalArgumentException("Viaje no encontrado");
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudo guardar la información del viaje", e);
        }
    }

    private ViajeResponse obtenerPorId(Connection conexion, long id) throws SQLException {
        try (PreparedStatement ps = conexion.prepareStatement(SELECT_VIAJES + " WHERE v.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new IllegalArgumentException("Viaje no encontrado");
                return mapearViaje(rs);
            }
        }
    }

    // Construye la respuesta con las columnas de viaje y los totales de combustible.
    private ViajeResponse mapearViaje(ResultSet rs) throws SQLException {
        var inicio = rs.getTimestamp("fecha_inicio").toLocalDateTime();
        var finalizado = rs.getTimestamp("fecha_final");
        return new ViajeResponse(rs.getLong("id"), rs.getString("conductor_username"),
                rs.getString("conductor_nombre"), rs.getString("origen"), rs.getString("destino"),
                rs.getDouble("distancia_prevista_km"), rs.getDouble("combustible_previsto_litros"),
                rs.getDouble("kilometraje_inicio"), decimalNullable(rs, "kilometraje_final"),
                decimalNullable(rs, "kilometraje_real"), rs.getString("carga_descripcion"),
                rs.getString("destinatario_nombre"), rs.getString("destinatario_telefono"),
                rs.getString("estado"), rs.getDouble("litros_cargados"),
                rs.getDouble("gasto_combustible"), inicio,
                finalizado == null ? null : finalizado.toLocalDateTime());
    }

    private Double decimalNullable(ResultSet rs, String columna) throws SQLException {
        Object valor = rs.getObject(columna);
        return valor instanceof Number numero ? numero.doubleValue() : null;
    }
}
