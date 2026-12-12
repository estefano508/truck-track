package edu.org.trucktrack.viaje.service;

import edu.org.trucktrack.viaje.dto.AlertaRequest;
import edu.org.trucktrack.viaje.dto.CombustibleRequest;
import edu.org.trucktrack.viaje.dto.FinalizarViajeRequest;
import edu.org.trucktrack.viaje.dto.NotificacionResponse;
import edu.org.trucktrack.viaje.dto.ViajeRequest;
import edu.org.trucktrack.viaje.dto.ViajeResponse;
import edu.org.trucktrack.viaje.repository.ViajeRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ViajeService {
    private final ViajeRepository repository;

    public ViajeService(ViajeRepository repository) {
        this.repository = repository;
    }

    // Valida las mediciones de salida y los datos de la entrega.
    public ViajeResponse crear(ViajeRequest datos, String username, String nombre) {
        if (datos == null) throw new IllegalArgumentException("Los datos del viaje son obligatorios");
        validarTexto(datos.origen(), "El punto de partida es obligatorio");
        validarTexto(datos.destino(), "El destino es obligatorio");
        validarTexto(datos.cargaDescripcion(), "Describe la carga transportada");
        validarTexto(datos.destinatarioNombre(), "El nombre del destinatario es obligatorio");
        validarTexto(datos.destinatarioTelefono(), "El teléfono del destinatario es obligatorio");
        validarLongitud(datos.origen(), 300, "El punto de partida es demasiado largo");
        validarLongitud(datos.destino(), 300, "El destino es demasiado largo");
        validarLongitud(datos.cargaDescripcion(), 500, "La descripción de la carga es demasiado larga");
        validarLongitud(datos.destinatarioNombre(), 120, "El nombre del destinatario es demasiado largo");
        validarLongitud(datos.destinatarioTelefono(), 40, "El teléfono del destinatario es demasiado largo");
        validarNumero(datos.distanciaPrevistaKm(), "La distancia de ruta debe ser mayor que cero", false);
        validarNumero(datos.combustiblePrevistoLitros(), "El combustible previsto no es válido", false);
        validarNumero(datos.kilometrajeInicio(), "El kilometraje inicial no es válido", true);
        validarImagen(datos.fotoInicio(), "Adjunta la foto del kilometraje inicial");
        if (listar(username, false).stream().anyMatch(viaje -> "EN_CURSO".equals(viaje.estado()))) {
            throw new IllegalArgumentException("Finaliza tu recorrido activo antes de iniciar otro");
        }
        ViajeResponse viaje = repository.crear(datos, username, nombre);
        repository.registrarNotificacion(viaje.id(), username,
                "Nuevo envío registrado: " + viaje.origen() + " → " + viaje.destino());
        return viaje;
    }

    public List<ViajeResponse> listar(String username, boolean admin) {
        return repository.listar(username, admin);
    }

    // Calcula el recorrido real a partir del kilometraje de cierre.
    public ViajeResponse finalizar(long id, FinalizarViajeRequest datos, String username, boolean admin) {
        if (datos == null) throw new IllegalArgumentException("Los datos de cierre son obligatorios");
        validarNumero(datos.kilometrajeFinal(), "El kilometraje final no es válido", true);
        validarImagen(datos.fotoFinal(), "Adjunta la foto del kilometraje final");
        ViajeResponse viaje = obtenerPropio(id, username, admin);
        if (datos.kilometrajeFinal() < viaje.kilometrajeInicio()) {
            throw new IllegalArgumentException("El kilometraje final no puede ser menor al inicial");
        }
        if (!"EN_CURSO".equals(viaje.estado())) {
            throw new IllegalArgumentException("El viaje ya está finalizado");
        }
        ViajeResponse finalizado = repository.finalizar(id, datos);
        repository.registrarNotificacion(id, viaje.conductorUsername(),
                "Recorrido completado: " + viaje.origen() + " → " + viaje.destino());
        return finalizado;
    }

    // Comprueba la propiedad del viaje y valida la carga y su factura.
    public void combustible(long id, CombustibleRequest datos, String username, boolean admin) {
        if (datos == null) throw new IllegalArgumentException("Los datos de combustible son obligatorios");
        ViajeResponse viaje = obtenerPropio(id, username, admin);
        if (!Double.isFinite(datos.litros()) || datos.litros() <= 0 || !Double.isFinite(datos.precio()) || datos.precio() < 0) {
            throw new IllegalArgumentException("Ingresa litros y precio válidos");
        }
        if (!"EN_CURSO".equals(viaje.estado())) {
            throw new IllegalArgumentException("No se puede registrar combustible en un viaje finalizado");
        }
        validarAdjunto(datos.factura());
        repository.registrarCombustible(id, datos);
        repository.registrarNotificacion(id, viaje.conductorUsername(),
                "Carga de combustible registrada: " + datos.litros() + " L · $" + datos.precio());
    }

    public void alerta(long id, AlertaRequest datos, String username, boolean admin) {
        if (datos == null) throw new IllegalArgumentException("Los datos de la alerta son obligatorios");
        obtenerPropio(id, username, admin);
        ViajeResponse viaje = obtenerPropio(id, username, admin);
        if (datos.mensaje() == null || datos.mensaje().isBlank() || datos.mensaje().length() > 300
                || !Double.isFinite(datos.latitud()) || datos.latitud() < -90 || datos.latitud() > 90
                || !Double.isFinite(datos.longitud()) || datos.longitud() < -180 || datos.longitud() > 180) {
            throw new IllegalArgumentException("Los datos de la alerta no son válidos");
        }
        if (!"EN_CURSO".equals(viaje.estado())) {
            throw new IllegalArgumentException("El seguimiento del viaje ya finalizó");
        }
        repository.registrarAlerta(id, viaje.conductorUsername(), datos);
    }

    public List<NotificacionResponse> notificaciones(String username, boolean admin) {
        return repository.notificaciones(username, admin);
    }

    // Aplica la visibilidad por usuario antes de cambiar un viaje.
    private ViajeResponse obtenerPropio(long id, String username, boolean admin) {
        return listar(username, admin).stream()
                .filter(viaje -> viaje.id() == id)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Viaje no encontrado"));
    }

    private void validarTexto(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) throw new IllegalArgumentException(mensaje);
    }

    private void validarLongitud(String valor, int maximo, String mensaje) {
        if (valor.length() > maximo) throw new IllegalArgumentException(mensaje);
    }

    private void validarNumero(double valor, String mensaje, boolean ceroPermitido) {
        if (!Double.isFinite(valor) || (ceroPermitido ? valor < 0 : valor <= 0)) {
            throw new IllegalArgumentException(mensaje);
        }
    }

    private void validarImagen(String foto, String mensaje) {
        if (foto == null || foto.isBlank()) throw new IllegalArgumentException(mensaje);
        validarTamanio(foto);
        if (!foto.matches("^data:image/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$")) {
            throw new IllegalArgumentException("El archivo debe ser una imagen JPG, PNG o WebP");
        }
    }

    private void validarAdjunto(String adjunto) {
        validarTamanio(adjunto);
        if (adjunto != null && !adjunto.isBlank()
                && !adjunto.matches("^data:(image/(jpeg|png|webp)|application/pdf);base64,[A-Za-z0-9+/=]+$")) {
            throw new IllegalArgumentException("La factura debe ser una imagen o un PDF");
        }
    }

    private void validarTamanio(String adjunto) {
        if (adjunto != null && adjunto.length() > 2_800_000) {
            throw new IllegalArgumentException("Cada archivo debe pesar menos de 2 MB");
        }
    }
}
