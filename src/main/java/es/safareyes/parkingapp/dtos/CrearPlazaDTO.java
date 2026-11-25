package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CrearPlazaDTO(
        @NotNull(message = "El número de plaza es obligatorio")
        @Positive(message = "El número de plaza debe ser positivo")
        Integer numero,

        @NotNull(message = "La planta es obligatoria")
        @Min(value = -3, message = "La planta debe ser -1, -2 o -3")
        @Max(value = -1, message = "La planta debe ser -1, -2 o -3")
        Integer planta,

        TipoPlaza tipo,

        EstadoPlaza estado
) {
}
