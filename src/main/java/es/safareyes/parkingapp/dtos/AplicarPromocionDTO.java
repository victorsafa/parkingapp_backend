package es.safareyes.parkingapp.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AplicarPromocionDTO(
        @NotNull(message = "La promoción es obligatoria")
        @Positive(message = "El identificador de la promoción debe ser positivo")
        Long idPromocion
) {
}
