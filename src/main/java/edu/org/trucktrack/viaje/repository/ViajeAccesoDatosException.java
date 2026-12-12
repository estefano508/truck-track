package edu.org.trucktrack.viaje.repository;

public class ViajeAccesoDatosException extends RuntimeException {
    public ViajeAccesoDatosException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
