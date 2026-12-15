package edu.org.trucktrack.viaje.service;

// Distingue una entidad ausente de un conflicto con el estado actual del recorrido.
public class ReglaViaje extends RuntimeException {
    public final int estado;

    public ReglaViaje(int estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }
}
