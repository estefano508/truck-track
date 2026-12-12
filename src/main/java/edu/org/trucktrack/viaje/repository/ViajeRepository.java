package edu.org.trucktrack.viaje.repository;

import edu.org.trucktrack.viaje.dto.AlertaRequest;
import edu.org.trucktrack.viaje.dto.CombustibleRequest;
import edu.org.trucktrack.viaje.dto.FinalizarViajeRequest;
import edu.org.trucktrack.viaje.dto.NotificacionResponse;
import edu.org.trucktrack.viaje.dto.ViajeRequest;
import edu.org.trucktrack.viaje.dto.ViajeResponse;

import java.util.List;

public interface ViajeRepository {
    ViajeResponse crear(ViajeRequest request, String username, String nombre);
    List<ViajeResponse> listar(String username, boolean administrador);
    ViajeResponse finalizar(long id, FinalizarViajeRequest request);
    void registrarCombustible(long id, CombustibleRequest request);
    void registrarAlerta(long id, String username, AlertaRequest request);
    void registrarNotificacion(long id, String username, String mensaje);
    List<NotificacionResponse> notificaciones(String username, boolean administrador);
}
