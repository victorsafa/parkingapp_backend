package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.validaciones.MatriculaValida;
import jakarta.validation.constraints.NotNull;

public record PagarTicketDTO(
        @NotNull(message = "La matrícula es obligatoria")
        @MatriculaValida
        String matricula
) {
}
