package edu.org.trucktrack.integracion;

// Registro externo sin dependencia de rutas ni usuarios de la flota.
public record ConductorExterno(String id, String placa, String nombre, String apellido,
                              String cedula, String correo) { }
