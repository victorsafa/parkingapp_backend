package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.ImporteTicketDTO;
import es.safareyes.parkingapp.dtos.TicketDTO;
import es.safareyes.parkingapp.modelos.Ticket;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;
import java.util.List;

@Mapper(componentModel = "spring", uses = {PlazaMapper.class, TarifaMapper.class, PromocionMapper.class})
public interface TicketMapper {

    @Mapping(source = "abonado.idAbonado", target = "idAbonado")
    TicketDTO toDto(Ticket ticket);

    List<TicketDTO> toDto(List<Ticket> tickets);

    @Mapping(source = "importe", target = "importe")
    ImporteTicketDTO toImporteDto(Ticket ticket, BigDecimal importe);
}
