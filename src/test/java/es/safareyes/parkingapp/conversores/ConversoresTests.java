package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.AbonadoDTO;
import es.safareyes.parkingapp.dtos.CambiarEstadoPlazaDTO;
import es.safareyes.parkingapp.dtos.CrearAbonadoDTO;
import es.safareyes.parkingapp.dtos.CrearPlazaDTO;
import es.safareyes.parkingapp.dtos.CrearTarifaDTO;
import es.safareyes.parkingapp.dtos.ImporteTicketDTO;
import es.safareyes.parkingapp.dtos.TicketDTO;
import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import es.safareyes.parkingapp.modelos.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringJUnitConfig(ConversoresTests.Configuracion.class)
class ConversoresTests {

    @TestConfiguration
    @ComponentScan(basePackageClasses = PlazaMapper.class)
    static class Configuracion {
    }

    @Autowired
    private PlazaMapper plazaMapper;

    @Autowired
    private TarifaMapper tarifaMapper;

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private PromocionMapper promocionMapper;

    @Autowired
    private AbonadoMapper abonadoMapper;

    @Test
    void convierteRelacionesBidireccionalesSinRecursion() {
        Plaza plaza = Plaza.builder().idPlaza(1L).numero(2).planta(-1)
                .tipo(TipoPlaza.NORMAL).estado(EstadoPlaza.OCUPADA).build();
        Tarifa tarifa = Tarifa.builder().idTarifa(3L).precioPorMinuto(new BigDecimal("0.0250")).build();
        Abonado abonado = Abonado.builder().idAbonado(4L).build();
        Ticket ticket = Ticket.builder().idTicket(5L).matricula("1234BCD")
                .estado(EstadoTicket.ACTIVO).plaza(plaza).tarifa(tarifa).abonado(abonado)
                .descuento(60).importeDes(new BigDecimal("1.50")).build();
        Promocion promocion = Promocion.builder().idPromocion(6L).nombre("Gimnasio")
                .tipo(TipoPromocion.GIMNASIO).minDescuento(60).activa(true).ticket(ticket).build();
        ticket.getPromociones().add(promocion);
        tarifa.getTickets().add(ticket);
        abonado.getTickets().add(ticket);

        TicketDTO dto = ticketMapper.toDto(ticket);

        assertEquals(1L, dto.plaza().idPlaza());
        assertEquals(new BigDecimal("0.0250"), dto.tarifa().precioPorMinuto());
        assertEquals(4L, dto.idAbonado());
        assertEquals(60, dto.descuento());
        assertEquals(new BigDecimal("1.50"), dto.importeDes());
        assertEquals(1, dto.promociones().size());
        assertEquals(6L, dto.promociones().getFirst().idPromocion());
        assertEquals(dto, ticketMapper.toDto(List.of(ticket)).getFirst());
    }

    @Test
    void admiteRelacionesOpcionalesAusentes() {
        Ticket ticket = Ticket.builder().idTicket(1L).build();
        Abonado abonado = Abonado.builder().idAbonado(2L).build();

        assertNull(ticketMapper.toDto(ticket).idAbonado());
        assertTrue(ticketMapper.toDto(ticket).promociones().isEmpty());
        assertNull(abonadoMapper.toDto(abonado).idUsuario());
        assertNull(ticketMapper.toDto((Ticket) null));
        assertTrue(promocionMapper.toDto(List.of()).isEmpty());
    }

    @Test
    void importeUsaElValorCalculadoSinModificarElTicket() {
        Ticket ticket = Ticket.builder().idTicket(1L).matricula("1234BCD")
                .estado(EstadoTicket.ACTIVO).importe(new BigDecimal("2.00")).build();

        ImporteTicketDTO dto = ticketMapper.toImporteDto(ticket, new BigDecimal("3.50"));

        assertEquals(1L, dto.idTicket());
        assertEquals("1234BCD", dto.matricula());
        assertEquals(new BigDecimal("3.50"), dto.importe());
        assertEquals(new BigDecimal("2.00"), ticket.getImporte());
        assertEquals(EstadoTicket.ACTIVO, ticket.getEstado());
        assertNull(ticket.getHoraSalida());
    }

    @Test
    void actualizacionDeEstadoConservaElRestoDeLaPlaza() {
        Plaza plaza = Plaza.builder().idPlaza(1L).numero(2).planta(-3)
                .tipo(TipoPlaza.ELECTRICA).estado(EstadoPlaza.LIBRE).build();

        plazaMapper.actualizar(plaza, new CambiarEstadoPlazaDTO(EstadoPlaza.BLOQUEADA));

        assertEquals(EstadoPlaza.BLOQUEADA, plaza.getEstado());
        assertEquals(1L, plaza.getIdPlaza());
        assertEquals(2, plaza.getNumero());
        assertEquals(-3, plaza.getPlanta());
        assertEquals(TipoPlaza.ELECTRICA, plaza.getTipo());

        plazaMapper.actualizar(plaza, new CambiarEstadoPlazaDTO(null));

        assertEquals(EstadoPlaza.BLOQUEADA, plaza.getEstado());
    }

    @Test
    void creaPlazaSinAsignarIdentificador() {
        CrearPlazaDTO dto = new CrearPlazaDTO(2, -1, TipoPlaza.NORMAL, EstadoPlaza.LIBRE);

        Plaza plaza = plazaMapper.toEntity(dto);

        assertNull(plaza.getIdPlaza());
        assertEquals(-1, plaza.getPlanta());
        assertEquals(EstadoPlaza.LIBRE, plaza.getEstado());
        assertEquals(2, plazaMapper.toDto(List.of(plaza)).getFirst().numero());
    }

    @Test
    void creaTarifaConPrecisionYConservaLaColeccionInicial() {
        CrearTarifaDTO dto = new CrearTarifaDTO(new BigDecimal("0.0123"), 0,
                new BigDecimal("20.00"), LocalDate.of(2026, 11, 1));

        Tarifa tarifa = tarifaMapper.toEntity(dto);

        assertNull(tarifa.getIdTarifa());
        assertTrue(tarifa.getTickets().isEmpty());
        assertEquals(dto.precioPorMinuto(), tarifa.getPrecioPorMinuto());
        assertEquals(dto.fechaAplica(), tarifaMapper.toDto(tarifa).fechaAplica());
        tarifa.getTickets().add(new Ticket());
        assertEquals(1, tarifa.getTickets().size());
    }

    @Test
    void creaAbonadoSinInventarUsuarioNiTickets() {
        CrearAbonadoDTO dto = new CrearAbonadoDTO("Prueba", "prueba@example.com", "1234BCD",
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 7L);

        Abonado abonado = abonadoMapper.toEntity(dto);

        assertNull(abonado.getIdAbonado());
        assertNull(abonado.getUsuario());
        assertTrue(abonado.getTickets().isEmpty());
        assertEquals(dto.email(), abonado.getEmail());
        assertEquals(dto.fechaIni(), abonado.getFechaIni());
        assertEquals(dto.fechaFin(), abonado.getFechaFin());
    }

    @Test
    void abonadoExponeSoloElIdentificadorDeUsuario() {
        Usuario usuario = Usuario.builder().idUsuario(7L).nombre("Cuenta")
                .contrasena("dato-no-publicable").build();
        Abonado abonado = Abonado.builder().idAbonado(2L).nombre("Prueba").usuario(usuario).build();
        usuario.setAbonado(abonado);

        AbonadoDTO dto = abonadoMapper.toDto(abonado);

        assertEquals(7L, dto.idUsuario());
        assertEquals("Prueba", dto.nombre());
        assertFalse(dto.toString().contains(usuario.getContrasena()));
        assertFalse(dto.toString().contains(usuario.getNombre()));
    }
}
