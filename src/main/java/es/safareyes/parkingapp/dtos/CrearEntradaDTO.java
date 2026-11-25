package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.TipoPlaza;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CrearEntradaDTO(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 7, message = "La matrícula admite hasta 7 caracteres")
        String matricula,

        @NotNull(message = "El tipo de plaza es obligatorio")
        TipoPlaza tipo
) {
}
