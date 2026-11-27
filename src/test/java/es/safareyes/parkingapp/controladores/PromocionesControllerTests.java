package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@PruebaIntegracion
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class PromocionesControllerTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ITicketRepository tickets;

    @Autowired
    private IPromocionRepository promociones;

    @Autowired
    private IPlazaRepository plazas;

    @Autowired
    private ITarifaRepository tarifas;

    @Autowired
    private EntityManager entityManager;

    private Ticket ticket;
    private long ticketsIniciales;
    private long promocionesIniciales;
    private long plazasIniciales;
    private long tarifasIniciales;

    @BeforeTransaction
    void contarDatosIniciales() {
        ticketsIniciales = tickets.count();
        promocionesIniciales = promociones.count();
        plazasIniciales = plazas.count();
        tarifasIniciales = tarifas.count();
    }

    @BeforeEach
    void prepararTicket() {
        Plaza plaza = crearPlazaOcupada(9950);
        Tarifa tarifa = tarifas.saveAndFlush(Tarifa.builder().precioPorMinuto(new BigDecimal("0.1000"))
                .minCortesia(5).topeMaximo(new BigDecimal("100.00")).fechaAplica(LocalDate.now()).build());
        ticket = tickets.saveAndFlush(Ticket.builder().matricula("9950PRM")
                .horaEntrada(LocalDateTime.now().minusMinutes(300).plusSeconds(30))
                .estado(EstadoTicket.ACTIVO).descuento(0).plaza(plaza).tarifa(tarifa).build());
    }

    @AfterTransaction
    void comprobarRollback() {
        assertEquals(ticketsIniciales, tickets.count());
        assertEquals(promocionesIniciales, promociones.count());
        assertEquals(plazasIniciales, plazas.count());
        assertEquals(tarifasIniciales, tarifas.count());
    }

    @Test
    void aplicaPromocionYGuardaAmbosLadosDeLaRelacion() throws Exception {
        Promocion promocion = crearPromocion(60, true);

        aplicar(promocion).andExpect(status().isOk())
                .andExpect(jsonPath("$.idPromocion").value(promocion.getIdPromocion()))
                .andExpect(jsonPath("$.minDescuento").value(60))
                .andExpect(jsonPath("$.ticket").doesNotExist());

        Ticket guardado = recargarTicket();
        assertEquals(60, guardado.getDescuento());
        assertEquals(1, guardado.getPromociones().size());
        assertEquals(promocion.getIdPromocion(), guardado.getPromociones().getFirst().getIdPromocion());
        assertEquals(ticket.getIdTicket(), promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket().getIdTicket());
        assertNull(guardado.getImporteDes());
    }

    @Test
    void promocionRepetidaDevuelve409SinDuplicarElRegistro() throws Exception {
        Promocion promocion = crearPromocion(60, true);
        aplicar(promocion).andExpect(status().isOk());

        aplicar(promocion).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Elemento duplicado"));

        Ticket guardado = recargarTicket();
        assertEquals(1, guardado.getPromociones().size());
        assertEquals(60, guardado.getDescuento());
    }

    @Test
    void promocionInactivaDevuelve422SinAsociarse() throws Exception {
        Promocion promocion = crearPromocion(60, false);

        aplicar(promocion).andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("La promoción no está activa"));

        Ticket guardado = recargarTicket();
        assertTrue(guardado.getPromociones().isEmpty());
        assertEquals(0, guardado.getDescuento());
        assertNull(promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket());
    }

    @Test
    void acepta60Mas120YLosUsaAlConsultarYPagar() throws Exception {
        Promocion primera = crearPromocion(60, true);
        aplicar(primera).andExpect(status().isOk());
        aplicar(crearPromocion(120, true)).andExpect(status().isOk());

        Ticket guardado = recargarTicket();
        assertEquals(180, guardado.getDescuento());
        assertEquals(2, guardado.getPromociones().size());
        mvc.perform(get("/api/v1/tickets/9950PRM/importe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importe").value(12.00));
        assertNull(guardado.getHoraSalida());
        assertNull(guardado.getImporte());
        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9950PRM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO"))
                .andExpect(jsonPath("$.descuento").value(180))
                .andExpect(jsonPath("$.importe").value(12.00))
                .andExpect(jsonPath("$.importeDes").value(18.00));

        Promocion desactivada = promociones.findById(primera.getIdPromocion()).orElseThrow();
        desactivada.setActiva(false);
        promociones.saveAndFlush(desactivada);
        entityManager.clear();

        mvc.perform(get("/api/v1/tickets/{id}", ticket.getIdTicket()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descuento").value(180))
                .andExpect(jsonPath("$.importe").value(12.00))
                .andExpect(jsonPath("$.importeDes").value(18.00))
                .andExpect(jsonPath("$.promociones.length()").value(2));
    }

    @Test
    void superar180Devuelve422YConservaElDescuentoAnterior() throws Exception {
        Promocion anterior = crearPromocion(120, true);
        Promocion nueva = crearPromocion(61, true);
        aplicar(anterior).andExpect(status().isOk());

        aplicar(nueva).andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("Un ticket no puede acumular más de 180 minutos de promoción"));

        Ticket guardado = recargarTicket();
        assertEquals(120, guardado.getDescuento());
        assertEquals(1, guardado.getPromociones().size());
        assertEquals(anterior.getIdPromocion(), guardado.getPromociones().getFirst().getIdPromocion());
        assertEquals(EstadoTicket.ACTIVO, guardado.getEstado());
        assertNull(guardado.getImporteDes());
        assertNull(promociones.findById(nueva.getIdPromocion()).orElseThrow().getTicket());
    }

    @Test
    void acumulaPromocionesPorDebajoDelLimite() throws Exception {
        aplicar(crearPromocion(60, true)).andExpect(status().isOk());
        aplicar(crearPromocion(119, true)).andExpect(status().isOk());

        Ticket guardado = recargarTicket();
        assertEquals(179, guardado.getDescuento());
        assertEquals(2, guardado.getPromociones().size());
    }

    @Test
    void noAplicaPromocionesDespuesDelPago() throws Exception {
        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9950PRM\"}"))
                .andExpect(status().isOk());
        Promocion promocion = crearPromocion(60, true);

        aplicar(promocion).andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("Solo se pueden aplicar promociones a tickets activos"));

        assertEquals(EstadoTicket.PAGADO, recargarTicket().getEstado());
        assertNull(promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket());
    }

    @Test
    void noMueveUnaPromocionRegistradaEnOtroTicket() throws Exception {
        Promocion promocion = crearPromocion(60, true);
        aplicar(promocion).andExpect(status().isOk());
        Ticket otro = tickets.saveAndFlush(Ticket.builder().matricula("9951PRM")
                .horaEntrada(LocalDateTime.now()).estado(EstadoTicket.ACTIVO).descuento(0)
                .plaza(crearPlazaOcupada(9951)).tarifa(ticket.getTarifa()).build());

        mvc.perform(post("/api/v1/tickets/{id}/descuentos", otro.getIdTicket())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPromocion\":" + promocion.getIdPromocion() + "}"))
                .andExpect(status().isConflict());

        assertEquals(1, recargarTicket().getPromociones().size());
        assertTrue(tickets.findDetalleById(otro.getIdTicket()).orElseThrow().getPromociones().isEmpty());
        assertEquals(ticket.getIdTicket(), promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket().getIdTicket());
    }

    @Test
    void promocionDesactivadaNoDescuentaPeroConservaSuRegistro() throws Exception {
        Promocion promocion = crearPromocion(120, true);
        aplicar(promocion).andExpect(status().isOk());
        promocion.setActiva(false);
        promociones.saveAndFlush(promocion);

        mvc.perform(get("/api/v1/tickets/9950PRM/importe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importe").value(30.00));
        assertEquals(1, recargarTicket().getPromociones().size());
        aplicar(crearPromocion(90, true)).andExpect(status().isOk());

        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9950PRM\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descuento").value(90))
                .andExpect(jsonPath("$.importe").value(21.00))
                .andExpect(jsonPath("$.importeDes").value(9.00))
                .andExpect(jsonPath("$.promociones.length()").value(2));

        Ticket guardado = recargarTicket();
        assertEquals(90, guardado.getDescuento());
        assertEquals(2, guardado.getPromociones().size());
        Promocion historica = promociones.findById(promocion.getIdPromocion()).orElseThrow();
        assertFalse(historica.getActiva());
        assertEquals(guardado.getIdTicket(), historica.getTicket().getIdTicket());
    }

    @Test
    void ticketInexistenteDevuelve404SinConsumirLaPromocion() throws Exception {
        Promocion promocion = crearPromocion(60, true);

        mvc.perform(post("/api/v1/tickets/{id}/descuentos", Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPromocion\":" + promocion.getIdPromocion() + "}"))
                .andExpect(status().isNotFound());

        assertNull(promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket());
    }

    private Plaza crearPlazaOcupada(int numero) {
        while (plazas.existsByNumeroAndPlanta(numero, -1)) {
            numero++;
        }
        return plazas.saveAndFlush(Plaza.builder().numero(numero).planta(-1)
                .tipo(TipoPlaza.NORMAL).estado(EstadoPlaza.OCUPADA).build());
    }

    private Promocion crearPromocion(int minutos, boolean activa) {
        return promociones.saveAndFlush(Promocion.builder().nombre("Prueba promociones HTTP")
                .tipo(TipoPromocion.MANUAL).minDescuento(minutos).activa(activa).build());
    }

    private ResultActions aplicar(Promocion promocion) throws Exception {
        return mvc.perform(post("/api/v1/tickets/{id}/descuentos", ticket.getIdTicket())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idPromocion\":" + promocion.getIdPromocion() + "}"));
    }

    private Ticket recargarTicket() {
        entityManager.flush();
        entityManager.clear();
        return tickets.findDetalleById(ticket.getIdTicket()).orElseThrow();
    }
}
