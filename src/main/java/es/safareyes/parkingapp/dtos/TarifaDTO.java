package es.safareyes.parkingapp.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TarifaDTO(
        Long idTarifa,
        BigDecimal precioPorMinuto,
        Integer minCortesia,
        BigDecimal topeMaximo,
        LocalDate fechaAplica
) {
}
