package edu.org.trucktrack.integracion.service;

import edu.org.trucktrack.integracion.dto.Carga.*;
import edu.org.trucktrack.integracion.dto.Carga;
import edu.org.trucktrack.integracion.model.ConductorExterno;
import edu.org.trucktrack.integracion.repository.CargaRepository;
import edu.org.trucktrack.integracion.repository.ConductorExternoRepository;

import java.util.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CargaService {
    private final CargaRepository cargas;
    private final ConductorExternoRepository directorio;
    private final ConductorExternoService conductores;

    public CargaService(CargaRepository cargas, ConductorExternoRepository directorio, ConductorExternoService conductores) {
        this.cargas = cargas;
        this.directorio = directorio;
        this.conductores = conductores;
    }

    // Una llamada SOAP confirma el lote, los contadores y los errores en la misma transacción.
    @Transactional
    public Resultado enviar(Lote lote) {
        if (lote.archivo().isBlank() || lote.archivo().length() > 255 || lote.total() < 1
                || lote.total() > 500000 || lote.filas().isEmpty() || lote.filas().size() > 1000)
            throw new IllegalArgumentException("Archivo, total o tamaño de lote inválido");
        long id = lote.cargaId() == 0 ? cargas.iniciar(lote.archivo(), lote.total()) : lote.cargaId();
        Carga actual = cargas.obtener(id, true);
        int avance = actual.procesadas() + lote.filas().size();
        // La primera línea es la cabecera. Un reenvío nunca suma dos veces las mismas filas.
        if (!"EN_PROCESO".equals(actual.estado()) || !actual.archivo().equals(lote.archivo())
                || actual.total() != lote.total() || avance > lote.total()
                || lote.primeraLinea() != actual.procesadas() + 2)
            throw new IllegalArgumentException("Lote fuera de secuencia o carga cerrada");

        var validas = new ArrayList<ConductorExterno>();
        var lineas = new ArrayList<Integer>();
        var errores = new ArrayList<ErrorFila>();
        int numero = lote.primeraLinea();
        for (var fila : lote.filas()) {
            try {
                validas.add(conductores.validar(fila, false));
                lineas.add(numero);
            } catch (IllegalArgumentException error) {
                errores.add(new ErrorFila(numero, "RECHAZADA", error.getMessage()));
            }
            numero++;
        }
        int rechazadas = errores.size();
        int[] cambios = directorio.insertarPorFila(validas);
        if (cambios.length != validas.size()) throw new IllegalStateException("Batch incompleto");
        int duplicadas = 0;
        for (int n = 0; n < cambios.length; n++) {
            if (cambios[n] == 0) {
                duplicadas++;
                errores.add(new ErrorFila(lineas.get(n), "DUPLICADA", "ID, cédula o placa ya registrados"));
            } else if (cambios[n] != 1) throw new IllegalStateException("Sin conteo exacto por fila");
        }
        errores.sort(Comparator.comparingInt(ErrorFila::linea));
        cargas.guardarErrores(id, errores);
        return new Resultado(cargas.avanzar(id, validas.size()-duplicadas, duplicadas, rechazadas,
                avance == lote.total()), errores);
    }

    public Carga consultar(long id) { return cargas.obtener(id, false); }
    public List<Carga> historial(int pagina) { return cargas.listar(paginaValida(pagina)); }
    public List<ErrorFila> errores(long id, int pagina) { return cargas.errores(id, paginaValida(pagina)); }

    private int paginaValida(int pagina) {
        if (pagina < 0) throw new IllegalArgumentException("Página inválida");
        return pagina;
    }
}
