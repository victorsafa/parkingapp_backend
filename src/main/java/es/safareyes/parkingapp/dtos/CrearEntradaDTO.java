package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.validaciones.MatriculaValida;
import jakarta.validation.constraints.NotNull;

public record CrearEntradaDTO(
        @NotNull(message = "La matrícula es obligatoria")
        @MatriculaValida
        String matricula,

        @NotNull(message = "El tipo de plaza es obligatorio")
        TipoPlaza tipo
) {
}
