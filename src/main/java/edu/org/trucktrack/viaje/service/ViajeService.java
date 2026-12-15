package edu.org.trucktrack.viaje.service;

import edu.org.trucktrack.viaje.dto.*;
import edu.org.trucktrack.viaje.repository.ViajeRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import edu.org.trucktrack.validacion.service.CamposInvalidos;

@Service
public class ViajeService {
    private final ViajeRepository repository;

    public ViajeService(ViajeRepository repository) {
        this.repository = repository;
    }

    // Valida las mediciones de salida y los datos de la entrega.
    public ViajeResponse crear(ViajeRequest datos, String username, String nombre) {
        if (datos == null) throw new IllegalArgumentException("Los datos del viaje son obligatorios");
        texto("origen", datos.origen(), 300);
        texto("destino", datos.destino(), 300);
        if (datos.origen().strip().equalsIgnoreCase(datos.destino().strip()))
            throw new CamposInvalidos("destino", "El destino debe ser distinto del origen");
        validarEntrega(datos.cargaDescripcion(), datos.destinatarioNombre(), datos.destinatarioTelefono());
        if (!importeValido(datos.distanciaPrevistaKm()))
            throw new CamposInvalidos("destino", "Revisa la distancia calculada");
        if (!importeValido(datos.combustiblePrevistoLitros()))
            throw new CamposInvalidos("rendimientoLitros", "El combustible previsto debe ser positivo");
        odometro("kilometrajeInicio", datos.kilometrajeInicio());
        adjunto("fotoInicio", datos.fotoInicio(), false);
        return repository.crear(datos, username, nombre);
    }

    public List<ViajeResponse> listar(String username, boolean admin) {
        return repository.listar(username, admin);
    }

    // Calcula el recorrido real a partir del kilometraje de cierre.
    public ViajeResponse finalizar(long id, FinalizarViajeRequest datos, String username, boolean admin) {
        if (datos == null) throw new IllegalArgumentException("Los datos de cierre son obligatorios");
        odometro("kilometrajeFinal", datos.kilometrajeFinal());
        adjunto("fotoFinal", datos.fotoFinal(), false);
        ViajeResponse viaje = obtenerPropio(id, username, admin);
        if (datos.kilometrajeFinal() < viaje.kilometrajeInicio()) {
            throw new CamposInvalidos("kilometrajeFinal", "El kilometraje final no puede ser menor al inicial");
        }
        if (!"EN_CURSO".equals(viaje.estado())) {
            throw new ReglaViaje(409, "El viaje ya está finalizado");
        }
        return repository.finalizar(id, datos);
    }

    // La propiedad se comprueba antes de cualquier operación sobre el detalle.
    public ViajeResponse editar(long id, EntregaRequest datos, String usuario) {
        obtenerPropio(id, usuario, false);
        if (datos == null) throw new IllegalArgumentException("Faltan datos de entrega");
        validarEntrega(datos.cargaDescripcion(), datos.destinatarioNombre(), datos.destinatarioTelefono());
        return repository.editar(id, datos);
    }

    public void eliminar(long id, String usuario) {
        obtenerPropio(id, usuario, false);
        repository.eliminar(id);
    }

    public List<CargaResponse> cargas(long id, String usuario, boolean admin) {
        obtenerPropio(id, usuario, admin);
        return repository.cargas(id);
    }

    public CargaResponse combustible(long id, Long carga, CombustibleRequest datos, String usuario) {
        obtenerPropio(id, usuario, false);
        if (datos == null) throw new IllegalArgumentException("Falta la carga");
        var errores = new java.util.LinkedHashMap<String,String>();
        if (!importeValido(datos.litros())) errores.put("litros", "Ingresa litros positivos con hasta dos decimales");
        if (!importeValido(datos.precio())) errores.put("precio", "Ingresa un total positivo con hasta dos decimales");
        if (!errores.isEmpty()) throw new CamposInvalidos(errores);
        adjunto("factura", datos.factura(), true);
        return repository.guardarCarga(id, carga, datos);
    }

    private boolean importeValido(double valor) {
        return Double.isFinite(valor) && valor > 0 && valor < 100000000
                && java.math.BigDecimal.valueOf(valor).stripTrailingZeros().scale() <= 2;
    }

    public void eliminarCarga(long id, long carga, String usuario) {
        obtenerPropio(id, usuario, false);
        repository.eliminarCarga(id, carga);
    }

    public void alerta(long id, AlertaRequest datos, String username, boolean admin) {
        if (datos == null) throw new IllegalArgumentException("Los datos de la alerta son obligatorios");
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
    public ViajeResponse obtenerPropio(long id, String username, boolean admin) {
        ViajeResponse viaje = repository.obtener(id);
        if (!admin && !username.equals(viaje.conductorUsername()))
            throw new ReglaViaje(403, "Este viaje pertenece a otro conductor");
        return viaje;
    }

    private void texto(String campo, String valor, int limite) {
        if (valor == null || valor.isBlank() || valor.length() > limite)
            throw new CamposInvalidos(campo, "Campo obligatorio de hasta " + limite + " caracteres");
    }

    private void validarEntrega(String carga, String nombre, String telefono) {
        texto("cargaDescripcion", carga, 500);
        texto("destinatarioNombre", nombre, 120);
        texto("destinatarioTelefono", telefono, 40);
        if (!telefono.strip().matches("[+]?[0-9 ()-]+") || !telefono.replaceAll("[^0-9]", "").matches("[0-9]{7,15}"))
            throw new CamposInvalidos("destinatarioTelefono", "Ingresa un teléfono con 7 a 15 dígitos");
    }

    private void odometro(String campo, double lectura) {
        if (!Double.isFinite(lectura) || lectura < 0 || lectura >= 1e10
                || java.math.BigDecimal.valueOf(lectura).stripTrailingZeros().scale() > 2)
            throw new CamposInvalidos(campo, "Lectura fuera de rango o con más de dos decimales");
    }

    // El tamaño del archivo se mide en bytes decodificados, antes de guardar su representación Base64.
    private void adjunto(String campo, String datos, boolean factura) {
        if (factura && (datos == null || datos.isBlank())) return;
        if (datos == null || datos.length() > 2800000 || !datos.contains(","))
            throw new CamposInvalidos(campo, "Selecciona un archivo de hasta 2 MiB");
        int coma = datos.indexOf(',');
        String tipo = datos.substring(0, coma);
        if (!tipo.matches("data:image/(jpeg|png|webp);base64") && !(factura && tipo.equals("data:application/pdf;base64")))
            throw new CamposInvalidos(campo, "Formato de archivo no admitido");
        try {
            int bytes = java.util.Base64.getDecoder().decode(datos.substring(coma+1)).length;
            if (bytes > 0 && bytes <= 2 * 1024 * 1024) return;
        } catch (IllegalArgumentException invalido) {
            throw new CamposInvalidos(campo, "Archivo Base64 inválido");
        }
        throw new CamposInvalidos(campo, "El archivo está vacío o supera 2 MiB");
    }
}
