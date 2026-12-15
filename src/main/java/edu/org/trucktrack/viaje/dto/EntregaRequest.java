package edu.org.trucktrack.viaje.dto;

// La edición no admite cambiar el conductor, la ruta ni el odómetro de salida.
public record EntregaRequest(String cargaDescripcion, String destinatarioNombre, String destinatarioTelefono) {}
