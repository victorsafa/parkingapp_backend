package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PromocionServiceTests {

    private final IPromocionRepository promociones = mock(IPromocionRepository.class);
    private final ITicketRepository tickets = mock(ITicketRepository.class);
    private final PromocionService service = new PromocionService(promociones, tickets);

    @Test
    void asociacionMantieneAmbosLadosSinDuplicados() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion promocion = Promocion.builder().idPromocion(2L).activa(true).minDescuento(10).build();
        when(tickets.findDetalleById(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findById(2L)).thenReturn(Optional.of(promocion));
        when(promociones.save(promocion)).thenReturn(promocion);

        service.asociarATicket(2L, 1L);
        service.asociarATicket(2L, 1L);

        assertSame(ticket, promocion.getTicket());
        assertEquals(1, ticket.getPromociones().size());
        assertSame(promocion, ticket.getPromociones().getFirst());
        verify(promociones).save(promocion);
    }

    @Test
    void noTrasladaPromocionDeOtroTicket() {
        Ticket anterior = Ticket.builder().idTicket(3L).build();
        Ticket nuevo = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion promocion = Promocion.builder().activa(true).ticket(anterior).build();
        when(tickets.findDetalleById(1L)).thenReturn(Optional.of(nuevo));
        when(promociones.findById(2L)).thenReturn(Optional.of(promocion));

        assertThrows(IllegalStateException.class, () -> service.asociarATicket(2L, 1L));

        assertSame(anterior, promocion.getTicket());
        verify(promociones, never()).save(any());
    }
}
