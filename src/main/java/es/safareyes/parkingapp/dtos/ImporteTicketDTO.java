package es.safareyes.parkingapp.dtos;

import java.math.BigDecimal;

public record ImporteTicketDTO(
        Long idTicket,
        String matricula,
        BigDecimal importe
) {
}
