package es.safareyes.parkingapp.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PagarTicketDTO(
        @NotBlank(message = "La matrícula es obligatoria")
        @Size(max = 7, message = "La matrícula admite hasta 7 caracteres")
        String matricula
) {
}
