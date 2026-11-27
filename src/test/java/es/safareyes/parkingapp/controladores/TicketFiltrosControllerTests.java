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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class TicketFiltrosControllerTests {

    private static final String RUTA = "/api/v1/tickets";
    private static final String MATRICULA = "9973FLT";
    private static final LocalDateTime DESDE = LocalDateTime.of(2095, 11, 1, 0, 0);
    private static final LocalDateTime HASTA = LocalDateTime.of(2095, 11, 30, 23, 59, 59);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ITicketRepository tickets;
    @Autowired
    private IPlazaRepository plazas;
    @Autowired
    private ITarifaRepository tarifas;
    @Autowired
    private IPromocionRepository promociones;
    @Autowired
    private EntityManager entityManager;

    private Tarifa tarifa;
    private int antes;
    private int inicio;
    private int intermedio;
    private int fin;
    private int empatado;
    private int despues;

    @BeforeEach
    void prepararTickets() {
        tarifa = tarifas.save(Tarifa.builder().precioPorMinuto(new BigDecimal("0.1000"))
                .topeMaximo(new BigDecimal("20.00")).minCortesia(5)
                .fechaAplica(DESDE.toLocalDate().minusDays(1)).build());
        Plaza primera = crearPlaza(-1, EstadoPlaza.OCUPADA);
        Plaza segunda = crearPlaza(-2, EstadoPlaza.LIBRE);
        Plaza tercera = crearPlaza(-3, EstadoPlaza.LIBRE);

        antes = crearTicket(MATRICULA, DESDE.minusSeconds(1), EstadoTicket.PAGADO, primera);
        inicio = crearTicket(MATRICULA, DESDE, EstadoTicket.PAGADO, primera);
        intermedio = crearTicket("9974FLT", DESDE.plusDays(10), EstadoTicket.PAGADO, segunda);
        fin = crearTicket(MATRICULA, HASTA, EstadoTicket.ACTIVO, primera);
        empatado = crearTicket("9975FLT", HASTA, EstadoTicket.PAGADO, tercera);
        despues = crearTicket("9976FLT", HASTA.plusSeconds(1), EstadoTicket.PAGADO, primera);

        Ticket ticket = tickets.getReferenceById((long) empatado);
        promociones.save(Promocion.builder().nombre("Descuento activo").tipo(TipoPromocion.MANUAL)
                .minDescuento(10).activa(true).ticket(ticket).build());
        promociones.save(Promocion.builder().nombre("Descuento desactivado").tipo(TipoPromocion.MANUAL)
                .minDescuento(20).activa(false).ticket(ticket).build());
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void listaTodosConLaPaginacionPorDefecto() throws Exception {
        mvc.perform(get(RUTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(tickets.count()))
                .andExpect(jsonPath("$.content[*].idTicket", hasItems(antes, inicio, intermedio, fin, empatado, despues)));
    }

    @Test
    void filtraPorEstado() throws Exception {
        mvc.perform(get(RUTA).param("estado", "ACTIVO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].estado", everyItem(is("ACTIVO"))))
                .andExpect(jsonPath("$.content[*].idTicket", hasItem(fin)));
    }

    @ParameterizedTest
    @ValueSource(strings = {MATRICULA, "9973flt", "9973fLt"})
    void filtraPorMatriculaSinDistinguirMayusculas(String matricula) throws Exception {
        mvc.perform(get(RUTA).param("matricula", matricula))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idTicket", contains(fin, inicio, antes)));
    }

    @Test
    void filtraPorPlantaDeLaPlaza() throws Exception {
        mvc.perform(get(RUTA).param("planta", "-3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].plaza.planta", everyItem(is(-3))))
                .andExpect(jsonPath("$.content[*].idTicket", hasItem(empatado)));
    }

    @Test
    void filtraSoloDesdeIncluyendoElExtremo() throws Exception {
        mvc.perform(get(RUTA).param("desde", DESDE.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idTicket", contains(despues, empatado, fin, intermedio, inicio)));
    }

    @Test
    void filtraSoloHastaIncluyendoElExtremo() throws Exception {
        mvc.perform(get(RUTA).param("hasta", DESDE.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idTicket", hasItems(inicio, antes)))
                .andExpect(jsonPath("$.content[*].idTicket", not(hasItem(intermedio))));
    }

    @Test
    void filtraPorFechaDeEntradaIncluyendoAmbosExtremos() throws Exception {
        mvc.perform(get(RUTA).param("desde", DESDE.toString()).param("hasta", HASTA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idTicket", contains(empatado, fin, intermedio, inicio)));
    }

    @Test
    void combinaEstadoYPlanta() throws Exception {
        mvc.perform(get(RUTA).param("estado", "PAGADO").param("planta", "-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].estado", everyItem(is("PAGADO"))))
                .andExpect(jsonPath("$.content[*].plaza.planta", everyItem(is(-1))))
                .andExpect(jsonPath("$.content[*].idTicket", hasItems(despues, inicio, antes)))
                .andExpect(jsonPath("$.content[*].idTicket", not(hasItem(fin))));
    }

    @Test
    void combinaLosCincoFiltros() throws Exception {
        mvc.perform(get(RUTA).param("estado", "PAGADO").param("matricula", "9973flt").param("planta", "-1")
                        .param("desde", DESDE.toString()).param("hasta", HASTA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idTicket", contains(inicio)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void paginaLosTicketsFiltradosPorOrdenDeEntrada() throws Exception {
        mvc.perform(get(RUTA).param("desde", DESDE.toString()).param("hasta", HASTA.toString())
                        .param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[*].idTicket", contains(empatado, fin)))
                .andExpect(jsonPath("$.content[0].promociones[*].activa", containsInAnyOrder(true, false)))
                .andExpect(jsonPath("$.content[0].tarifa.idTarifa").value(tarifa.getIdTarifa()));

        mvc.perform(get(RUTA).param("desde", DESDE.toString()).param("hasta", HASTA.toString())
                        .param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[*].idTicket", contains(intermedio, inicio)));
    }

    @Test
    void devuelveUnaPaginaVaciaCuandoNoHayCoincidenciasExactas() throws Exception {
        mvc.perform(get(RUTA).param("matricula", "9973FLX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @ParameterizedTest
    @CsvSource({"estado,CERRADO", "planta,0", "planta,-4", "desde,incorrecta", "hasta,2026-02-30T00:00:00",
            "page,2147483647", "size,101"})
    void rechazaParametrosInvalidos(String parametro, String valor) throws Exception {
        mvc.perform(get(RUTA).param(parametro, valor)).andExpect(status().isBadRequest());
    }

    @Test
    void rechazaUnIntervaloInvertido() throws Exception {
        mvc.perform(get(RUTA).param("desde", HASTA.toString()).param("hasta", DESDE.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El intervalo de fechas no es válido"));
    }

    private Plaza crearPlaza(int planta, EstadoPlaza estado) {
        return plazas.save(Plaza.builder().planta(planta).numero(9973)
                .tipo(TipoPlaza.NORMAL).estado(estado).build());
    }

    private int crearTicket(String matricula, LocalDateTime entrada, EstadoTicket estado, Plaza plaza) {
        Ticket ticket = tickets.save(Ticket.builder().matricula(matricula).horaEntrada(entrada)
                .horaSalida(estado == EstadoTicket.PAGADO ? entrada.plusHours(1) : null)
                .estado(estado).plaza(plaza).tarifa(tarifa).descuento(0).build());
        return Math.toIntExact(ticket.getIdTicket());
    }
}
