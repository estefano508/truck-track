package edu.org.trucktrack.integracion;

import edu.org.trucktrack.validacion.service.ValidacionesEcuadorService;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
class ConductorExternoService {
    private record Correo(@Email String valor) {}
    record Filtros(String nombre, String apellido, String cedula, String placa) {}
    record Pagina(List<ConductorExterno> conductores, long total) {}

    private final ConductorExternoRepository repository;
    private final Validator validator;

    ConductorExternoService(ConductorExternoRepository repository, Validator validator) {
        this.repository = repository;
        this.validator = validator;
    }

    // Normaliza en un solo sitio tanto el alta directa como las filas del CSV.
    ConductorExterno validar(ConductorExterno c, boolean prueba) {
        String cedula = limpiar(c.cedula());
        validarCedula(cedula);
        String id = limpiar(c.id());
        String placa = limpiar(c.placa()).toUpperCase(Locale.ROOT);
        String nombre = obligatorio(c.nombre(), "nombre", 120);
        String apellido = obligatorio(c.apellido(), "apellido", 120);
        String correo = obligatorio(c.correo(), "correo", 254);
        if (!validator.validate(new Correo(correo)).isEmpty()) {
            throw new IllegalArgumentException("Correo inválido");
        }
        if (prueba && id.isEmpty()) id = "PRUEBA-" + cedula;
        id = obligatorio(id, "id", 80);
        if (!id.matches("[A-Za-z0-9._-]+")) throw new IllegalArgumentException("Identificador inválido");
        if (!prueba && id.startsWith("PRUEBA-")) throw new IllegalArgumentException("Identificador reservado");
        if (!(prueba && placa.isEmpty()) && !ValidacionesEcuadorService.esPlacaEcuatoriana(placa)) {
            throw new IllegalArgumentException("Placa ecuatoriana inválida");
        }
        return new ConductorExterno(id, placa, nombre, apellido, cedula, correo);
    }

    ConductorExterno registrar(ConductorExterno entrada) {
        ConductorExterno conductor = validar(entrada, false);
        if (repository.insertar(conductor) == 0) throw new IllegalArgumentException("ID, cédula o placa duplicados");
        return conductor;
    }

    Pagina listar(Filtros f, int pagina, int limite) {
        if (pagina < 0 || limite < 1 || limite > 1000) throw new IllegalArgumentException("Paginación inválida");
        return new Pagina(repository.listar(f.nombre(), f.apellido(), f.cedula(), f.placa(), pagina, limite), contar(f));
    }

    long contar(Filtros f) {
        return repository.contar(f.nombre(), f.apellido(), f.cedula(), f.placa());
    }

    List<ConductorExterno> buscar(String cedula, String placa) {
        if (!cedula.isEmpty()) validarCedula(cedula);
        String normalizada = placa.toUpperCase(Locale.ROOT);
        if (!normalizada.isEmpty() && !ValidacionesEcuadorService.esPlacaEcuatoriana(normalizada)) {
            throw new IllegalArgumentException("Placa ecuatoriana inválida");
        }
        return repository.buscar(cedula, normalizada);
    }

    private static void validarCedula(String cedula) {
        if (!ValidacionesEcuadorService.esCedulaEcuatoriana(cedula) || cedula.charAt(2) > '5') {
            throw new IllegalArgumentException("Cédula ecuatoriana inválida");
        }
    }

    private static String obligatorio(String valor, String campo, int maximo) {
        String limpio = limpiar(valor);
        if (limpio.isEmpty() || limpio.length() > maximo || limpio.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Campo inválido: " + campo);
        }
        return limpio;
    }

    static String limpiar(String valor) {
        return valor == null ? "" : valor.strip();
    }
}
