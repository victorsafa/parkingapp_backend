package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;

public record PlazaDTO(
        Long idPlaza,
        Integer numero,
        Integer planta,
        TipoPlaza tipo,
        EstadoPlaza estado
) {
}
