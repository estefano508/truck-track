package edu.org.trucktrack.viaje.repository;

import edu.org.trucktrack.viaje.dto.*;

import java.util.List;

public interface ViajeRepository {
    ViajeResponse crear(ViajeRequest request, String username, String nombre);
    List<ViajeResponse> listar(String username, boolean administrador);
    ViajeResponse finalizar(long id, FinalizarViajeRequest request);
    ViajeResponse obtener(long id);
    ViajeResponse editar(long id, EntregaRequest datos);
    void eliminar(long id);
    List<CargaResponse> cargas(long id);
    CargaResponse guardarCarga(long id, Long cargaId, CombustibleRequest datos);
    void eliminarCarga(long id, long cargaId);
    void registrarAlerta(long id, String username, AlertaRequest request);
    List<NotificacionResponse> notificaciones(String username, boolean administrador);
}
