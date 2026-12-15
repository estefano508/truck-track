package edu.org.trucktrack.integracion.repository;

import edu.org.trucktrack.integracion.model.ConductorExterno;

import java.util.List;

// Contrato de persistencia compartido por las altas y los ensayos CSV.
public interface ConductorExternoRepository {
    int insertar(ConductorExterno c);
    List<String> clavesDuplicadas(ConductorExterno c);
    int[] insertarPorFila(List<ConductorExterno> conductores);
    int insertarLote(List<ConductorExterno> conductores);
    List<ConductorExterno> listar(String nombre, String apellido, String cedula, String placa, int pagina, int limite);
    long contar(String nombre, String apellido, String cedula, String placa);
    List<ConductorExterno> buscar(String cedula, String placa);
    String placaPrueba(java.util.Set<String> placasPendientes);
}
