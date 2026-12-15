package edu.org.trucktrack.validacion.service;

import java.util.Map;

// Los nombres de campo coinciden con el DTO para que React pueda asociar cada aviso.
public class CamposInvalidos extends IllegalArgumentException {
    private final Map<String, String> campos;

    public CamposInvalidos(String campo, String mensaje) {
        this(Map.of(campo, mensaje));
    }

    public CamposInvalidos(Map<String, String> campos) {
        super(campos.values().iterator().next());
        this.campos = Map.copyOf(campos);
    }

    public Map<String, String> campos() { return campos; }
}
