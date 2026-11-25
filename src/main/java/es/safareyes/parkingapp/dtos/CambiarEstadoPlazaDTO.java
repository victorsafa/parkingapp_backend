package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import jakarta.validation.constraints.NotNull;

public record CambiarEstadoPlazaDTO(
        @NotNull(message = "El estado de la plaza es obligatorio")
        EstadoPlaza estado
) {
}
