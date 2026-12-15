package edu.org.trucktrack.conductor.service;

import edu.org.trucktrack.validacion.service.CamposInvalidos;
import edu.org.trucktrack.conductor.dto.ConductorRequest;
import edu.org.trucktrack.conductor.model.Conductor;
import edu.org.trucktrack.conductor.repository.ConductorRepository;
import edu.org.trucktrack.validacion.service.ValidacionesEcuadorService;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Capa de negocio: contiene las reglas y validaciones
 * para administrar los conductores de la flota de taxis.
 * No conoce HTTP, JSON ni Servlets.
 */
@Service
public class ConductorService {

    private final ConductorRepository conductorRepository;

    // Spring inyecta el repositorio.
    public ConductorService(ConductorRepository conductorRepository) {
        this.conductorRepository = conductorRepository;
    }

    // Consultar un conductor por su ID
    public Conductor obtenerConductor(Long id) {

        return conductorRepository.findById(id)
                .orElseThrow(() -> new ConductorNoEncontradoException(
                        "No existe un conductor con ID " + id
                ));
    }

    // Actualizar un conductor existente
    public synchronized Conductor actualizarConductor(
            Long id,
            ConductorRequest request) {

        // Comprobar que el conductor exista
        obtenerConductor(id);

        // Validar los nuevos datos
        Conductor datos = validar(request);

        // Comprobar que la placa no esté registrada en otro conductor
        if (conductorRepository.existsByPlacaAndIdNot(
                datos.placa(), id)) {

            throw new ConductorDuplicadoException(
                    "Ya existe otro conductor con esa placa"
            );
        }

        // Crear el objeto actualizado conservando el ID
        Conductor actualizado = new Conductor(
                id,
                datos.placa(),
                datos.conductor(),
                datos.ruta(),
                datos.estado()
        );

        // Guardar los cambios en PostgreSQL
        conductorRepository.update(actualizado);

        return actualizado;
    }

    // Consultar y filtrar conductores.
    public ConductorRepository.Pagina listarConductores(String placa, String ruta, String estado, int pagina, int limite) {
        if (pagina < 0 || limite < 1 || limite > 100) throw new IllegalArgumentException("Página o límite inválido");
        return conductorRepository.listar(placa == null ? "" : placa.trim(), ruta == null ? "" : ruta.trim(),
                estado == null ? "" : estado.trim(), pagina, limite);
    }

    // Registrar un nuevo conductor.
    public synchronized Conductor registrarConductor(
            ConductorRequest request) {

        Conductor datos = validar(request);
        if (conductorRepository.existsByPlaca(datos.placa())) {
            throw new ConductorDuplicadoException("La placa ya se encuentra registrada");
        }
        return conductorRepository.save(datos);
    }

    // Alta y edición aplican exactamente las mismas reglas y devuelven todos los errores.
    private Conductor validar(ConductorRequest request) {

        if (request == null) throw new IllegalArgumentException("Faltan los datos del conductor");
        String placa = limpiar(request.placa()).toUpperCase(java.util.Locale.ROOT);
        String nombre = limpiar(request.conductor());
        String ruta = limpiar(request.ruta());
        String estado = limpiar(request.estado());
        var errores = new java.util.LinkedHashMap<String,String>();
        if (!ValidacionesEcuadorService.esPlacaEcuatoriana(placa))
            errores.put("placa", "Ingresa una placa ecuatoriana válida");
        if (nombre.length() > 120 || !nombre.matches("^[\\p{L} ]+$"))
            errores.put("conductor", "Ingresa un nombre de hasta 120 caracteres con letras y espacios");
        if (ruta.isBlank() || ruta.length() > 150)
            errores.put("ruta", "Ingresa una ruta de hasta 150 caracteres");
        if (!estado.equalsIgnoreCase("Activo") && !estado.equalsIgnoreCase("Inactivo"))
            errores.put("estado", "Selecciona Activo o Inactivo");
        if (!errores.isEmpty()) throw new CamposInvalidos(errores);
        return new Conductor(null, placa, nombre, ruta, estado.equalsIgnoreCase("Activo") ? "Activo" : "Inactivo");
    }

    private String limpiar(String valor) {
        return valor == null ? "" : valor.strip();
    }


    public void eliminarConductor(Long id) {

        if (!conductorRepository.deleteById(id)) {
            throw new ConductorNoEncontradoException(
                    "No existe un conductor con ID " + id
            );
        }
    }

}
