
package edu.org.trucktrack.conductor.repository;

import edu.org.trucktrack.conductor.model.Conductor;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos de conductores.
 * Define las operaciones CRUD y consultas de apoyo.
 */
public interface ConductorRepository {
    record Pagina(List<Conductor> filas, long total) {}
    Pagina listar(String placa, String ruta, String estado, int pagina, int limite);
    Optional<Conductor> findById(Long id);  // R: consultar un conductor por su ID
    boolean existsByPlaca(String placa);     // Apoyo: comprobar si la placa ya existe
    boolean existsByPlacaAndIdNot(String placa, Long id);  // Apoyo: comprobar si otro conductor tiene esa placa
    Conductor save(Conductor conductor);    // C: insertar un conductor
    boolean update(Conductor conductor);     // U: actualizar un conductor
    boolean deleteById(Long id);            // D: eliminar un conductor
}
