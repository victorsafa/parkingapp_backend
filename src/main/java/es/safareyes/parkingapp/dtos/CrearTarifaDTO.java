package es.safareyes.parkingapp.dtos;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CrearTarifaDTO(
        @NotNull(message = "El precio por minuto es obligatorio")
        @PositiveOrZero(message = "El precio por minuto no puede ser negativo")
        @Digits(integer = 6, fraction = 4)
        BigDecimal precioPorMinuto,

        @NotNull(message = "Los minutos de cortesía son obligatorios")
        @PositiveOrZero(message = "Los minutos de cortesía no pueden ser negativos")
        Integer minCortesia,

        @NotNull(message = "El tope máximo es obligatorio")
        @PositiveOrZero(message = "El tope máximo no puede ser negativo")
        @Digits(integer = 8, fraction = 2)
        BigDecimal topeMaximo,

        @NotNull(message = "La fecha de aplicación es obligatoria")
        LocalDate fechaAplica
) {
}
