package edu.org.trucktrack.integracion.repository;

import edu.org.trucktrack.integracion.dto.Carga;

import java.util.List;

// El servicio decide qué guardar. La implementación JDBC decide cómo bloquear y persistir.
public interface CargaRepository {
    long iniciar(String archivo, int total);
    Carga obtener(long id, boolean bloquear);
    Carga avanzar(long id, int insertadas, int duplicadas, int rechazadas, boolean completa);
    void guardarErrores(long id, List<Carga.ErrorFila> errores);
    List<Carga> listar(int pagina);
    List<Carga.ErrorFila> errores(long id, int pagina);
}
