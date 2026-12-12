package edu.org.trucktrack.conductor.service;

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
    public List<Conductor> listarConductores(
            String placa, String ruta, String estado) {

        return conductorRepository.findAll()
                .stream()
                .filter(c -> placa == null || placa.isBlank()
                        || c.placa().equalsIgnoreCase(placa.trim()))
                .filter(c -> ruta == null || ruta.isBlank()
                        || c.ruta().toLowerCase()
                        .contains(ruta.trim().toLowerCase()))
                .filter(c -> estado == null || estado.isBlank()
                        || c.estado().equalsIgnoreCase(estado.trim()))
                .toList();
    }

    // Registrar un nuevo conductor.
    public synchronized Conductor registrarConductor(
            ConductorRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Los datos del conductor son obligatorios");
        }

        String placa = obligatorio(
                request.placa(), "La placa es obligatoria")
                .toUpperCase();

        String conductor = obligatorio(
                request.conductor(), "El nombre del conductor es obligatorio");

        String ruta = obligatorio(
                request.ruta(), "La ruta es obligatoria");

        String estado = obligatorio(
                request.estado(), "El estado es obligatorio");

        if (!ValidacionesEcuadorService.esPlacaEcuatoriana(placa)) {
            throw new IllegalArgumentException(
                    "La placa debe ser ecuatoriana y tener un código provincial válido, ejemplo: PBA-1234");
        }

        // Validar nombre del conductor.
        if (!conductor.matches("^[\\p{L} ]+$")) {
            throw new IllegalArgumentException(
                    "El nombre del conductor solo debe contener letras");
        }

        // Validar estado permitido.
        if (!estado.equalsIgnoreCase("Activo")
                && !estado.equalsIgnoreCase("Inactivo")) {

            throw new IllegalArgumentException(
                    "El estado debe ser Activo o Inactivo");
        }

        // Normalizar estado.
        estado = estado.substring(0, 1).toUpperCase()
                + estado.substring(1).toLowerCase();

        // Comprobar que la placa no esté registrada.
        if (conductorRepository.existsByPlaca(placa)) {
            throw new ConductorDuplicadoException(
                    "La placa ya se encuentra registrada");
        }

        // El repositorio genera el identificador.
        Conductor nuevoConductor = new Conductor(
                null,
                placa,
                conductor,
                ruta,
                estado
        );

        return conductorRepository.save(nuevoConductor);
    }

    // Validar campos obligatorios.
    private String obligatorio(String valor, String mensaje) {

        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }

        return valor.trim();
    }


    // Validar los datos recibidos del conductor
    private Conductor validar(ConductorRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Los datos del conductor son obligatorios"
            );
        }

        String placa = obligatorio(
                request.placa(),
                "La placa es obligatoria"
        ).toUpperCase();

        String nombre = obligatorio(
                request.conductor(),
                "El nombre del conductor es obligatorio"
        );

        String ruta = obligatorio(
                request.ruta(),
                "La ruta es obligatoria"
        );

        String estado = obligatorio(
                request.estado(),
                "El estado es obligatorio"
        );

        if (!ValidacionesEcuadorService.esPlacaEcuatoriana(placa)) {
            throw new IllegalArgumentException(
                    "La placa debe ser ecuatoriana y tener un código provincial válido, ejemplo: PBA-1234"
            );
        }

        // Validar nombre
        if (!nombre.matches("^[\\p{L} ]+$")) {
            throw new IllegalArgumentException(
                    "El nombre solo debe contener letras"
            );
        }

        // Validar estado
        if (!estado.equalsIgnoreCase("Activo")
                && !estado.equalsIgnoreCase("Inactivo")) {

            throw new IllegalArgumentException(
                    "El estado debe ser Activo o Inactivo"
            );
        }

        estado = estado.substring(0, 1).toUpperCase()
                + estado.substring(1).toLowerCase();

        return new Conductor(
                null,
                placa,
                nombre,
                ruta,
                estado
        );
    }


    public void eliminarConductor(Long id) {

        if (!conductorRepository.deleteById(id)) {
            throw new ConductorNoEncontradoException(
                    "No existe un conductor con ID " + id
            );
        }
    }

}
