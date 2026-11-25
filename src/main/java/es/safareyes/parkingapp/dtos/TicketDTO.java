package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.EstadoTicket;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record TicketDTO(
        Long idTicket,
        String matricula,
        LocalDateTime horaEntrada,
        LocalDateTime horaSalida,
        Integer minutos,
        BigDecimal importe,
        EstadoTicket estado,
        Integer descuento,
        BigDecimal importeDes,
        PlazaDTO plaza,
        TarifaDTO tarifa,
        Long idAbonado,
        List<PromocionDTO> promociones
) {
}
