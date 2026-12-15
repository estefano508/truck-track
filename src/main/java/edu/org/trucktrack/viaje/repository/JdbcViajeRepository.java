package edu.org.trucktrack.viaje.repository;

import edu.org.trucktrack.viaje.dto.*;
import edu.org.trucktrack.viaje.service.ReglaViaje;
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
        return transaccion(conexion -> {
            long id;
            try (PreparedStatement ps = conexion.prepareStatement(sql)) {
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
            }
            notificar(conexion, id, "Nuevo envío registrado");
            return obtenerPorId(conexion, id);
        });
    }

    // Aplica la visibilidad por conductor al consultar el historial.
    @Override
    public List<ViajeResponse> listar(String username, boolean administrador) {
        String sql = SELECT_VIAJES + (administrador ? "" : " WHERE v.conductor_username = ?") + " ORDER BY v.id DESC";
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
        return transaccion(c -> {
            activo(c, id);
            ejecutar(c, sql, datos.kilometrajeFinal(), datos.kilometrajeFinal(), datos.fotoFinal(), id);
            notificar(c, id, "Recorrido completado");
            return obtenerPorId(c, id);
        });
    }

    @Override
    public ViajeResponse obtener(long id) {
        try (Connection c = dataSource.getConnection()) {
            return obtenerPorId(c, id);
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudo consultar el viaje", e);
        }
    }

    @Override
    public ViajeResponse editar(long id, EntregaRequest datos) {
        return transaccion(c -> {
            activo(c, id);
            ejecutar(c, """
                    UPDATE viajes SET carga_descripcion=?, destinatario_nombre=?, destinatario_telefono=?
                    WHERE id=?
                    """, datos.cargaDescripcion().trim(), datos.destinatarioNombre().trim(),
                    datos.destinatarioTelefono().trim(), id);
            return obtenerPorId(c, id);
        });
    }

    @Override
    public void eliminar(long id) {
        transaccion(c -> {
            activo(c, id);
            // Evita que ON DELETE CASCADE borre facturas o incidentes de ruta.
            try (var ps = c.prepareStatement("""
                    SELECT EXISTS(SELECT FROM cargas_combustible WHERE viaje_id=?)
                        OR EXISTS(SELECT FROM alertas_ruta WHERE viaje_id=? AND latitud IS NOT NULL)
                    """)) {
                ps.setLong(1, id);
                ps.setLong(2, id);
                try (var rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getBoolean(1)) throw new ReglaViaje(409, "El viaje tiene cargas o alertas de ruta");
                }
            }
            ejecutar(c, "DELETE FROM viajes WHERE id=?", id);
            return null;
        });
    }

    private static final String CAMPOS = "id, litros, precio, fecha, COALESCE(factura, '') <> '' AS adjunta";

    private CargaResponse carga(ResultSet rs) throws SQLException {
        return new CargaResponse(rs.getLong("id"), rs.getBigDecimal("litros"), rs.getBigDecimal("precio"),
                rs.getTimestamp("fecha").toLocalDateTime(), rs.getBoolean("adjunta"));
    }

    @Override
    public List<CargaResponse> cargas(long id) {
        String sql = "SELECT " + CAMPOS + " FROM cargas_combustible WHERE viaje_id=? ORDER BY id DESC";
        try (var c = dataSource.getConnection(); var ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            List<CargaResponse> lista = new ArrayList<>();
            try (var rs = ps.executeQuery()) {
                while (rs.next()) lista.add(carga(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new ViajeAccesoDatosException("No se pudieron consultar las cargas", e);
        }
    }

    @Override
    public CargaResponse guardarCarga(long id, Long cargaId, CombustibleRequest datos) {
        return transaccion(c -> {
            activo(c, id);
            // El par de identificadores impide modificar una factura de otro recorrido.
            String sql = cargaId == null
                    ? "INSERT INTO cargas_combustible(litros,precio,factura,viaje_id) VALUES(?,?,?,?)"
                    : "UPDATE cargas_combustible SET litros=?, precio=?, factura=COALESCE(NULLIF(?,''),factura) WHERE viaje_id=? AND id=?";
            CargaResponse resultado;
            try (var ps = c.prepareStatement(sql + " RETURNING " + CAMPOS)) {
                ps.setBigDecimal(1, java.math.BigDecimal.valueOf(datos.litros()));
                ps.setBigDecimal(2, java.math.BigDecimal.valueOf(datos.precio()));
                ps.setString(3, datos.factura());
                ps.setLong(4, id);
                if (cargaId != null) ps.setLong(5, cargaId);
                try (var rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ReglaViaje(404, "Carga no encontrada");
                    resultado = carga(rs);
                }
            }
            notificar(c, id, "Combustible #" + resultado.id() + ": " + resultado.litros() + " L · $" + resultado.precio());
            return resultado;
        });
    }

    @Override
    public void eliminarCarga(long id, long cargaId) {
        transaccion(c -> {
            activo(c, id);
            ejecutar(c, "DELETE FROM cargas_combustible WHERE viaje_id=? AND id=?", id, cargaId);
            notificar(c, id, "Carga eliminada #" + cargaId);
            return null;
        });
    }

    // El bloqueo serializa las modificaciones de detalle con el cierre del viaje.
    private void activo(Connection c, long id) throws SQLException {
        try (var ps = c.prepareStatement("SELECT estado FROM viajes WHERE id=? FOR UPDATE")) {
            ps.setLong(1, id);
            try (var rs = ps.executeQuery()) {
                if (!rs.next()) throw new ReglaViaje(404, "Viaje no encontrado");
                if (!"EN_CURSO".equals(rs.getString(1))) throw new ReglaViaje(409, "El recorrido ya terminó");
            }
        }
    }

    private void notificar(Connection c, long id, String mensaje) throws SQLException {
        ejecutar(c, """
                INSERT INTO alertas_ruta(viaje_id,conductor_username,mensaje)
                SELECT id,conductor_username,? FROM viajes WHERE id=?
                """, mensaje, id);
    }

    private void ejecutar(Connection c, String sql, Object... valores) throws SQLException {
        try (var ps = c.prepareStatement(sql)) {
            for (int i = 0; i < valores.length; i++) ps.setObject(i + 1, valores[i]);
            if (ps.executeUpdate() != 1) throw new ReglaViaje(404, "Registro no encontrado");
        }
    }

    @FunctionalInterface
    private interface Operacion<T> {
        T aplicar(Connection c) throws SQLException;
    }

    // La notificación y el cambio de negocio comparten conexión y se confirman juntos.
    private <T> T transaccion(Operacion<T> operacion) {
        try (var c = dataSource.getConnection()) {
            c.setAutoCommit(false);
            try {
                T resultado = operacion.aplicar(c);
                c.commit();
                return resultado;
            } catch (SQLException | RuntimeException error) {
                try { c.rollback(); } catch (SQLException fallo) { error.addSuppressed(fallo); }
                throw error;
            }
        } catch (SQLException e) {
            if (e.getSQLState() != null && e.getSQLState().startsWith("23"))
                throw new ReglaViaje(409, "La operación incumple una restricción del viaje");
            throw new ViajeAccesoDatosException("No se pudo guardar la operación", e);
        }
    }

    @Override
    public void registrarAlerta(long id, String username, AlertaRequest datos) {
        transaccion(c -> {
            activo(c, id);
            ejecutar(c, """
                    INSERT INTO alertas_ruta (viaje_id, conductor_username, mensaje, latitud, longitud)
                    VALUES (?, ?, ?, ?, ?)
                    """, id, username, datos.mensaje(), datos.latitud(), datos.longitud());
            return null;
        });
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

    private ViajeResponse obtenerPorId(Connection conexion, long id) throws SQLException {
        try (PreparedStatement ps = conexion.prepareStatement(SELECT_VIAJES + " WHERE v.id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new ReglaViaje(404, "Viaje no encontrado");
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
