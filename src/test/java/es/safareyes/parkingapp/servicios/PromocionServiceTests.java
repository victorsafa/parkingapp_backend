package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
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
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));
        when(promociones.save(promocion)).thenReturn(promocion);

        service.asociarATicket(2L, 1L);
        assertThrows(ElementoDuplicado.class, () -> service.asociarATicket(2L, 1L));

        assertSame(ticket, promocion.getTicket());
        assertEquals(1, ticket.getPromociones().size());
        assertSame(promocion, ticket.getPromociones().getFirst());
        assertEquals(10, ticket.getDescuento());
        verify(promociones).save(promocion);
    }

    @Test
    void noTrasladaPromocionDeOtroTicket() {
        Ticket anterior = Ticket.builder().idTicket(3L).build();
        Ticket nuevo = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion promocion = Promocion.builder().activa(true).ticket(anterior).build();
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(nuevo));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));

        assertThrows(IllegalStateException.class, () -> service.asociarATicket(2L, 1L));

        assertSame(anterior, promocion.getTicket());
        verify(promociones, never()).save(any());
    }

    @Test
    void aceptaExactamente180MinutosAcumulados() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).descuento(60).build();
        Promocion anterior = Promocion.builder().idPromocion(3L).activa(true).minDescuento(60).ticket(ticket).build();
        Promocion nueva = Promocion.builder().idPromocion(2L).activa(true).minDescuento(120).build();
        ticket.getPromociones().add(anterior);
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(nueva));

        service.asociarATicket(2L, 1L);

        assertEquals(180, ticket.getDescuento());
        assertEquals(2, ticket.getPromociones().size());
        assertSame(ticket, anterior.getTicket());
        assertSame(ticket, nueva.getTicket());
        verify(promociones).save(nueva);
    }

    @Test
    void rechaza181MinutosSinAlterarElRegistroAnterior() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).descuento(120).build();
        Promocion anterior = Promocion.builder().idPromocion(3L).activa(true).minDescuento(120).ticket(ticket).build();
        Promocion nueva = Promocion.builder().idPromocion(2L).activa(true).minDescuento(61).build();
        ticket.getPromociones().add(anterior);
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(nueva));

        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));

        assertEquals(120, ticket.getDescuento());
        assertEquals(1, ticket.getPromociones().size());
        assertSame(anterior, ticket.getPromociones().getFirst());
        assertNull(nueva.getTicket());
        verify(promociones, never()).save(any());
    }

    @Test
    void rechazaPromocionInactiva() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).descuento(0).build();
        Promocion promocion = Promocion.builder().idPromocion(2L).activa(false).minDescuento(60).build();
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));

        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));

        assertNull(promocion.getTicket());
        assertTrue(ticket.getPromociones().isEmpty());
        assertEquals(0, ticket.getDescuento());
        verify(promociones, never()).save(any());
    }

    @Test
    void rechazaTicketPagado() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.PAGADO).build();
        Promocion promocion = Promocion.builder().idPromocion(2L).activa(true).minDescuento(60).build();
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));

        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));

        assertNull(promocion.getTicket());
        verify(promociones, never()).save(any());
    }

    @Test
    void conservaPromocionesInactivasSinSumarlasAlDescuento() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion anterior = Promocion.builder().idPromocion(3L).activa(false).minDescuento(120).ticket(ticket).build();
        Promocion nueva = Promocion.builder().idPromocion(2L).activa(true).minDescuento(180).build();
        ticket.getPromociones().add(anterior);
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(nueva));

        service.asociarATicket(2L, 1L);

        assertEquals(180, ticket.getDescuento());
        assertEquals(2, ticket.getPromociones().size());
        assertSame(ticket, anterior.getTicket());
    }

    @Test
    void rechazaPromocionIndividualMayorQue180() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion promocion = Promocion.builder().idPromocion(2L).activa(true).minDescuento(181).build();
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));

        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));

        assertTrue(ticket.getPromociones().isEmpty());
        assertNull(promocion.getTicket());
        verify(promociones, never()).save(any());
    }

    @Test
    void rechazaMinutosNegativosONulos() {
        Ticket ticket = Ticket.builder().idTicket(1L).estado(EstadoTicket.ACTIVO).build();
        Promocion promocion = Promocion.builder().idPromocion(2L).activa(true).minDescuento(-1).build();
        when(tickets.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(promociones.findByIdParaActualizar(2L)).thenReturn(Optional.of(promocion));

        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));
        promocion.setMinDescuento(null);
        assertThrows(ReglaNegocioException.class, () -> service.asociarATicket(2L, 1L));

        assertTrue(ticket.getPromociones().isEmpty());
        assertNull(promocion.getTicket());
        verify(promociones, never()).save(any());
    }
}
