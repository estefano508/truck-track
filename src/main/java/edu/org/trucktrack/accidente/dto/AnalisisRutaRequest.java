package edu.org.trucktrack.accidente.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AnalisisRutaRequest(
        @NotEmpty @Size(max = 10000) List<@Valid CoordenadaRuta> puntos,
        @DecimalMin("1") @DecimalMax("5000") double distanciaMetros
) {
    public record CoordenadaRuta(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitud,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitud
    ) {}
}
