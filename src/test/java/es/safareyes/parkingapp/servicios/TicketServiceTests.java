package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TicketServiceTests {

    private ITicketRepository ticketRepository;
    private PlazaService plazaService;
    private TarifaService tarifaService;
    private AbonadoService abonadoService;
    private TicketService ticketService;
    private Ticket ticket;
    private Tarifa tarifa;
    private Plaza plaza;

    @BeforeEach
    void preparar() {
        ticketRepository = mock(ITicketRepository.class);
        plazaService = mock(PlazaService.class);
        tarifaService = mock(TarifaService.class);
        abonadoService = mock(AbonadoService.class);
        ticketService = new TicketService(ticketRepository, plazaService, tarifaService, abonadoService);
        tarifa = Tarifa.builder()
                .precioPorMinuto(new BigDecimal("0.10"))
                .minCortesia(5)
                .topeMaximo(new BigDecimal("20.00"))
                .build();
        plaza = Plaza.builder().idPlaza(1L).estado(EstadoPlaza.OCUPADA).build();
        ticket = Ticket.builder()
                .idTicket(1L)
                .matricula("1234BCD")
                .horaEntrada(LocalDateTime.now().minusMinutes(60).plusSeconds(30))
                .estado(EstadoTicket.ACTIVO)
                .tarifa(tarifa)
                .plaza(plaza)
                .build();
        when(ticketRepository.findDetalleById(1L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.findByIdParaActualizar(1L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void rechazaMatriculaConTicketActivo() {
        when(ticketRepository.existsByMatriculaAndEstado("1234BCD", EstadoTicket.ACTIVO)).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> ticketService.crearEntrada("1234BCD", TipoPlaza.NORMAL));

        verify(ticketRepository, never()).save(any());
        verifyNoInteractions(plazaService);
    }

    @Test
    void entradaAsociaTarifaAbonadoYPlazaOcupada() {
        Abonado abonado = Abonado.builder().idAbonado(3L).build();
        when(tarifaService.obtenerTarifaVigente(any())).thenReturn(tarifa);
        when(abonadoService.buscarVigentePorMatricula(eq("1234BCD"), any())).thenReturn(Optional.of(abonado));
        when(plazaService.buscarPrimeraLibre(TipoPlaza.NORMAL)).thenReturn(Optional.of(plaza));
        when(plazaService.cambiarEstado(1L, EstadoPlaza.LIBRE, EstadoPlaza.OCUPADA)).thenReturn(plaza);

        Ticket entrada = ticketService.crearEntrada("1234BCD", TipoPlaza.NORMAL);

        assertEquals(EstadoTicket.ACTIVO, entrada.getEstado());
        assertSame(tarifa, entrada.getTarifa());
        assertSame(abonado, entrada.getAbonado());
        assertSame(plaza, entrada.getPlaza());
        assertNotNull(entrada.getHoraEntrada());
        assertNull(entrada.getHoraSalida());
    }

    @Test
    void entradaSinPlazasNoGuardaTicket() {
        when(tarifaService.obtenerTarifaVigente(any())).thenReturn(tarifa);
        when(plazaService.buscarPrimeraLibre(TipoPlaza.NORMAL)).thenReturn(Optional.empty());

        assertThrows(ReglaNegocioException.class, () -> ticketService.crearEntrada("1234BCD", TipoPlaza.NORMAL));

        verify(ticketRepository, never()).save(any());
        verify(plazaService, never()).cambiarEstado(anyLong(), any(), any());
    }

    @Test
    void entradaSinTarifaNoOcupaPlaza() {
        when(tarifaService.obtenerTarifaVigente(any())).thenThrow(new IllegalStateException("Sin tarifa"));

        assertThrows(IllegalStateException.class, () -> ticketService.crearEntrada("1234BCD", TipoPlaza.NORMAL));

        verifyNoInteractions(plazaService);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void importeCuentaTodosLosMinutosAlSuperarLaCortesia() {
        assertEquals(new BigDecimal("6.00"), ticketService.consultarImporteActual(1L));
        assertNull(ticket.getImporte());
        assertNull(ticket.getHoraSalida());
        verify(ticketRepository, never()).save(any());
    }

    @ParameterizedTest
    @CsvSource({"250, 0.00", "300, 0.00", "301, 0.60", "3600, 6.00"})
    void importeRespetaLaCortesiaYRedondeaLosMinutos(long segundos, String esperado) {
        assertEquals(new BigDecimal(esperado), consultarImporteTras(segundos));
    }

    @ParameterizedTest
    @CsvSource({"300, 20.00", "1440, 20.00", "1441, 20.10", "2880, 40.00", "2881, 40.10", "3180, 60.00"})
    void importeRespetaElTopePorBloquesDe24Horas(int minutos, String esperado) {
        assertEquals(new BigDecimal(esperado), consultarImporteTras(minutos * 60L));
    }

    @Test
    void importeAplicaSoloPromocionesActivas() {
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(10).build());
        ticket.getPromociones().add(Promocion.builder().activa(false).minDescuento(100).build());

        assertEquals(new BigDecimal("5.00"), ticketService.consultarImporteActual(1L));
    }

    @Test
    void cortesiaSeCompruebaConLaEstanciaAntesDelDescuento() {
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(5).build());

        assertEquals(new BigDecimal("0.10"), consultarImporteTras(301));
    }

    @Test
    void descuentoPuedeCubrirLosMinutosDelUltimoBloque() {
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(1).build());

        assertEquals(new BigDecimal("20.00"), consultarImporteTras(1441 * 60L));
    }

    @Test
    void descuentoNoGeneraImporteNegativo() {
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(100).build());

        assertEquals(new BigDecimal("0.00"), ticketService.consultarImporteActual(1L));
    }

    @Test
    void importeSeRedondeaACentimos() {
        tarifa.setPrecioPorMinuto(new BigDecimal("0.0123"));

        assertEquals(new BigDecimal("0.74"), ticketService.consultarImporteActual(1L));
    }

    @Test
    void redondeaUnaSolaVezTrasSumarLosBloques() {
        tarifa.setPrecioPorMinuto(new BigDecimal("0.0101"));

        assertEquals(new BigDecimal("29.09"), consultarImporteTras(2880 * 60L));
    }

    @Test
    void abonadoVigenteConsultaCero() {
        when(abonadoService.estaVigente(eq("1234BCD"), any())).thenReturn(true);

        assertEquals(new BigDecimal("0.00"), ticketService.consultarImporteActual(1L));
    }

    @Test
    void pagoGuardaImporteFinalYLiberaPlaza() {
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(10).build());
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE)).thenReturn(plaza);

        Ticket pagado = ticketService.pagarTicket(1L);

        assertEquals(EstadoTicket.PAGADO, pagado.getEstado());
        assertNotNull(pagado.getHoraSalida());
        assertEquals(60, pagado.getMinutos());
        assertEquals(10, pagado.getDescuento());
        assertEquals(new BigDecimal("5.00"), pagado.getImporte());
        assertEquals(new BigDecimal("1.00"), pagado.getImporteDes());
        verify(plazaService).cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE);
        verify(ticketRepository).save(ticket);
    }

    @Test
    void pagoRecargaLasPromocionesTrasLiberarLaPlaza() {
        Promocion promocion = Promocion.builder().activa(true).minDescuento(10).build();
        ticket.getPromociones().add(promocion);
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE)).thenAnswer(invocation -> {
            promocion.setActiva(false);
            return plaza;
        });

        Ticket pagado = ticketService.pagarTicket(1L);

        assertEquals(0, pagado.getDescuento());
        assertEquals(new BigDecimal("6.00"), pagado.getImporte());
        assertEquals(new BigDecimal("0.00"), pagado.getImporteDes());
        assertEquals(1, pagado.getPromociones().size());
        assertFalse(pagado.getPromociones().getFirst().getActiva());
        InOrder orden = inOrder(ticketRepository, plazaService);
        orden.verify(ticketRepository).findByIdParaActualizar(1L);
        orden.verify(plazaService).cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE);
        orden.verify(ticketRepository).findDetalleById(1L);
    }

    @Test
    void pagoDeAbonadoVigenteEsCero() {
        Abonado abonado = Abonado.builder().idAbonado(3L).build();
        when(abonadoService.buscarVigentePorMatricula(eq("1234BCD"), any())).thenReturn(Optional.of(abonado));
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE)).thenReturn(plaza);

        Ticket pagado = ticketService.pagarTicket(1L);

        assertEquals(new BigDecimal("0.00"), pagado.getImporte());
        assertEquals(EstadoTicket.PAGADO, pagado.getEstado());
        assertNotNull(pagado.getHoraSalida());
        assertEquals(60, pagado.getMinutos());
        assertSame(abonado, pagado.getAbonado());
        verify(plazaService).cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE);
    }

    @Test
    void abonoCaducadoAlPagarNoEximeDelPago() {
        ticket.setAbonado(Abonado.builder().idAbonado(3L).build());
        when(abonadoService.buscarVigentePorMatricula(eq("1234BCD"), any())).thenReturn(Optional.empty());
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE)).thenReturn(plaza);

        assertEquals(new BigDecimal("6.00"), ticketService.pagarTicket(1L).getImporte());
    }

    @Test
    void ticketPagadoConservaImporteYNoAdmiteOtroPago() {
        ticket.setEstado(EstadoTicket.PAGADO);
        ticket.setImporte(new BigDecimal("3.25"));

        assertEquals(new BigDecimal("3.25"), ticketService.consultarImporteActual(1L));
        assertThrows(IllegalStateException.class, () -> ticketService.pagarTicket(1L));

        verifyNoInteractions(plazaService, abonadoService);
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void falloAlLiberarPlazaNoMarcaTicketComoPagado() {
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE))
                .thenThrow(new IllegalStateException("Estado cambiado"));

        assertThrows(IllegalStateException.class, () -> ticketService.pagarTicket(1L));

        assertEquals(EstadoTicket.ACTIVO, ticket.getEstado());
        assertNull(ticket.getHoraSalida());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void importeAcumulaLosMinutosDeDistintasPromociones() {
        ticket.setHoraEntrada(LocalDateTime.now().minusMinutes(300).plusSeconds(30));
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(60).build());
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(120).build());

        assertEquals(new BigDecimal("12.00"), ticketService.consultarImporteActual(1L));
        assertNull(ticket.getImporte());
        assertNull(ticket.getHoraSalida());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void importeLimitaLosDescuentosAntiguosA180SinBorrarPromociones() {
        ticket.setHoraEntrada(LocalDateTime.now().minusMinutes(300).plusSeconds(30));
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(120).build());
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(120).build());

        assertEquals(new BigDecimal("12.00"), ticketService.consultarImporteActual(1L));
        assertEquals(2, ticket.getPromociones().size());
        assertEquals(120, ticket.getPromociones().getFirst().getMinDescuento());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void pagoGuardaElLimiteYElImporteDescontado() {
        ticket.setHoraEntrada(LocalDateTime.now().minusMinutes(300).plusSeconds(30));
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(120).build());
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(120).build());
        when(plazaService.cambiarEstado(1L, EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE)).thenReturn(plaza);

        Ticket pagado = ticketService.pagarTicket(1L);

        assertEquals(180, pagado.getDescuento());
        assertEquals(new BigDecimal("12.00"), pagado.getImporte());
        assertEquals(new BigDecimal("8.00"), pagado.getImporteDes());
        assertEquals(2, pagado.getPromociones().size());
        verify(ticketRepository).save(ticket);
    }

    @Test
    void acumulacionNoDesbordaConDatosAntiguosExcesivos() {
        ticket.setHoraEntrada(LocalDateTime.now().minusMinutes(300).plusSeconds(30));
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(Integer.MAX_VALUE).build());
        ticket.getPromociones().add(Promocion.builder().activa(true).minDescuento(Integer.MAX_VALUE).build());

        assertEquals(new BigDecimal("12.00"), ticketService.consultarImporteActual(1L));
    }

    @Test
    void minutosInvalidosNoSeUtilizanParaCalcularElCobro() {
        Promocion promocion = Promocion.builder().activa(true).minDescuento(-1).build();
        ticket.getPromociones().add(promocion);

        assertThrows(ReglaNegocioException.class, () -> ticketService.consultarImporteActual(1L));
        promocion.setMinDescuento(null);
        assertThrows(ReglaNegocioException.class, () -> ticketService.consultarImporteActual(1L));

        assertNull(ticket.getImporte());
        verify(ticketRepository, never()).save(any());
    }

    private BigDecimal consultarImporteTras(long segundos) {
        LocalDateTime ahora = LocalDateTime.of(2026, 11, 26, 12, 0);
        ticket.setHoraEntrada(ahora.minusSeconds(segundos));
        try (var reloj = mockStatic(LocalDateTime.class, CALLS_REAL_METHODS)) {
            reloj.when(LocalDateTime::now).thenReturn(ahora);
            return ticketService.consultarImporteActual(1L);
        }
    }
}
