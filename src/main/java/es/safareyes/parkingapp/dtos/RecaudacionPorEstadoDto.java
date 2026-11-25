package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.EstadoTicket;

import java.math.BigDecimal;

public record RecaudacionPorEstadoDto(
        EstadoTicket estado,
        BigDecimal total
) {
}