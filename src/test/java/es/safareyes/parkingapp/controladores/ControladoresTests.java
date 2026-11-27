package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@PruebaIntegracion
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class ControladoresTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private IPlazaRepository plazas;

    @Autowired
    private ITarifaRepository tarifas;

    @Autowired
    private ITicketRepository tickets;

    @Autowired
    private IPromocionRepository promociones;

    @Autowired
    private IAbonadoRepository abonados;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void listadoDePlazasAplicaFiltrosYPaginacion() throws Exception {
        Plaza plaza = crearPlaza(EstadoPlaza.LIBRE);

        mvc.perform(get("/api/v1/plazas").param("planta", "-3").param("tipo", "ELECTRICA")
                        .param("estado", "LIBRE").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].idPlaza", hasItem(plaza.getIdPlaza().intValue())))
                .andExpect(jsonPath("$.content[*].estado", everyItem(is("LIBRE"))))
                .andExpect(jsonPath("$.size").value(100));
    }

    @Test
    void disponibilidadDevuelveSoloPlazasLibres() throws Exception {
        Plaza plaza = crearPlaza(EstadoPlaza.LIBRE);

        mvc.perform(get("/api/v1/plazas/disponibilidad").param("planta", "-3").param("tipo", "ELECTRICA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].idPlaza", hasItem(plaza.getIdPlaza().intValue())))
                .andExpect(jsonPath("$[*].estado", everyItem(is("LIBRE"))));
    }

    @Test
    void altaDePlazaDevuelve201YGuardaLaPlaza() throws Exception {
        long cantidad = plazas.count();
        int numero = 9901;
        while (plazas.existsByNumeroAndPlanta(numero, -1)) {
            numero++;
        }

        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero":%d,"planta":-1,"tipo":"NORMAL","estado":"LIBRE"}
                                """.formatted(numero)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numero").value(numero))
                .andExpect(jsonPath("$.estado").value("LIBRE"));

        assertEquals(cantidad + 1, plazas.count());
        assertTrue(plazas.existsByNumeroAndPlanta(numero, -1));
    }

    @Test
    void cambioDeEstadoSePersiste() throws Exception {
        Plaza plaza = crearPlaza(EstadoPlaza.LIBRE);

        mvc.perform(patch("/api/v1/plazas/{id}/estado", plaza.getIdPlaza())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"BLOQUEADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("BLOQUEADA"));

        assertEquals(EstadoPlaza.BLOQUEADA, plazas.findById(plaza.getIdPlaza()).orElseThrow().getEstado());
    }

    @Test
    void plazaOcupadaNoSePuedeBloquear() throws Exception {
        Plaza plaza = crearPlaza(EstadoPlaza.OCUPADA);

        mvc.perform(patch("/api/v1/plazas/{id}/estado", plaza.getIdPlaza())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"BLOQUEADA\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Una plaza ocupada no puede bloquearse"));
    }

    @Test
    void creaTarifaYConsultaSuVigencia() throws Exception {
        String respuesta = mvc.perform(post("/api/v1/tarifas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"precioPorMinuto":0.0123,"minCortesia":5,"topeMaximo":20.00,"fechaAplica":"2099-11-01"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.precioPorMinuto").value(0.0123))
                .andExpect(jsonPath("$.tickets").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(respuesta).get("idTarifa").asLong();

        assertEquals(new BigDecimal("0.0123"), tarifas.findById(id).orElseThrow().getPrecioPorMinuto());
        mvc.perform(get("/api/v1/tarifas/vigente").param("fecha", "2099-11-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTarifa").value(id));
    }

    @Test
    void tarifaVigenteInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/api/v1/tarifas/vigente").param("fecha", "0001-01-01"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Elemento no encontrado"));
    }

    @Test
    void entradaConsultaPromocionYPagoUsanServiciosReales() throws Exception {
        crearPlaza(EstadoPlaza.LIBRE);
        LocalDate hoy = LocalDate.now();
        Tarifa tarifaEntrada = tarifas.saveAndFlush(Tarifa.builder().precioPorMinuto(new BigDecimal("0.1000"))
                .minCortesia(5).topeMaximo(new BigDecimal("20.00")).fechaAplica(hoy.minusDays(2)).build());
        Promocion promocion = promociones.saveAndFlush(Promocion.builder().nombre("Prueba HTTP")
                .tipo(TipoPromocion.MANUAL).minDescuento(10).activa(true).build());
        String respuesta = mvc.perform(post("/api/v1/tickets/entrada").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9900TST\",\"tipo\":\"ELECTRICA\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.plaza.estado").value("OCUPADA"))
                .andExpect(jsonPath("$.tarifa.idTarifa").value(tarifaEntrada.getIdTarifa()))
                .andExpect(jsonPath("$.promociones").isArray())
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(respuesta).get("idTicket").asLong();
        var ticket = tickets.findById(id).orElseThrow();
        ticket.setHoraEntrada(LocalDateTime.now().minusMinutes(1500).plusSeconds(30));
        tickets.saveAndFlush(ticket);
        Long idPlaza = ticket.getPlaza().getIdPlaza();

        mvc.perform(post("/api/v1/tarifas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"precioPorMinuto":0.50,"minCortesia":0,"topeMaximo":200.00,"fechaAplica":"%s"}
                                """.formatted(hoy)))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/v1/tarifas/vigente").param("fecha", hoy.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precioPorMinuto").value(0.50));

        mvc.perform(get("/api/v1/tickets/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTicket").value(id))
                .andExpect(jsonPath("$.tarifa.tickets").doesNotExist())
                .andExpect(jsonPath("$.abonado").doesNotExist());

        mvc.perform(post("/api/v1/tickets/{id}/descuentos", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idPromocion\":" + promocion.getIdPromocion() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minDescuento").value(10))
                .andExpect(jsonPath("$.ticket").doesNotExist());
        assertEquals(id, promociones.findById(promocion.getIdPromocion()).orElseThrow().getTicket().getIdTicket());

        mvc.perform(get("/api/v1/tickets/9900TST/importe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idTicket").value(id))
                .andExpect(jsonPath("$.importe").value(25.00));

        entityManager.flush();
        entityManager.clear();
        var consultado = tickets.findDetalleById(id).orElseThrow();
        assertEquals(EstadoTicket.ACTIVO, consultado.getEstado());
        assertEquals(EstadoPlaza.OCUPADA, consultado.getPlaza().getEstado());
        assertNull(consultado.getHoraSalida());
        assertNull(consultado.getMinutos());
        assertNull(consultado.getImporte());
        assertNull(consultado.getImporteDes());
        assertEquals(10, consultado.getDescuento());
        assertEquals(1, consultado.getPromociones().size());
        assertEquals(promocion.getIdPromocion(), consultado.getPromociones().getFirst().getIdPromocion());

        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9900TST\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO"))
                .andExpect(jsonPath("$.horaSalida").isNotEmpty())
                .andExpect(jsonPath("$.minutos").value(1500))
                .andExpect(jsonPath("$.descuento").value(10))
                .andExpect(jsonPath("$.importe").value(25.00))
                .andExpect(jsonPath("$.importeDes").value(1.00))
                .andExpect(jsonPath("$.tarifa.idTarifa").value(tarifaEntrada.getIdTarifa()))
                .andExpect(jsonPath("$.plaza.estado").value("LIBRE"));

        entityManager.flush();
        entityManager.clear();
        var pagado = tickets.findById(id).orElseThrow();
        assertEquals(EstadoTicket.PAGADO, pagado.getEstado());
        assertNotNull(pagado.getHoraSalida());
        assertEquals(1500, pagado.getMinutos());
        assertEquals(new BigDecimal("25.00"), pagado.getImporte());
        assertEquals(new BigDecimal("1.00"), pagado.getImporteDes());
        assertEquals(EstadoPlaza.LIBRE, plazas.findById(idPlaza).orElseThrow().getEstado());
    }

    @Test
    void entradaDuplicadaDevuelve409() throws Exception {
        crearPlaza(EstadoPlaza.LIBRE);
        crearTarifaActual();
        String entrada = "{\"matricula\":\"9901TST\",\"tipo\":\"ELECTRICA\"}";
        mvc.perform(post("/api/v1/tickets/entrada").contentType(MediaType.APPLICATION_JSON).content(entrada))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/tickets/entrada").contentType(MediaType.APPLICATION_JSON).content(entrada))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La matrícula ya tiene un ticket activo"));
    }

    @Test
    void listadoYDetalleSerializanRelacionesSinTransaccionDelTest() throws Exception {
        Plaza plaza = crearPlaza(EstadoPlaza.OCUPADA);
        Tarifa tarifa = crearTarifaActual();
        var creado = tickets.saveAndFlush(es.safareyes.parkingapp.modelos.Ticket.builder()
                .matricula("9903TST").plaza(plaza).tarifa(tarifa).estado(EstadoTicket.ACTIVO)
                .horaEntrada(LocalDateTime.now()).build());
        Long id = creado.getIdTicket();
        TestTransaction.flagForCommit();
        TestTransaction.end();
        try {
            String respuesta = mvc.perform(get("/api/v1/tickets").param("size", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1))
                    .andReturn().getResponse().getContentAsString();
            var ticket = objectMapper.readTree(respuesta).get("content").get(0);
            assertEquals(id.longValue(), ticket.get("idTicket").asLong());
            assertTrue(ticket.get("plaza").isObject());
            assertTrue(ticket.get("tarifa").isObject());
            assertTrue(ticket.get("promociones").isArray());
            mvc.perform(get("/api/v1/tickets/{id}", id))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.promociones").isArray());
        } finally {
            TestTransaction.start();
            tickets.deleteById(id);
            tickets.flush();
            plazas.deleteById(plaza.getIdPlaza());
            tarifas.deleteById(tarifa.getIdTarifa());
            TestTransaction.flagForCommit();
            TestTransaction.end();
        }
    }

    @Test
    void promocionesDevuelveElCatalogoActivoComoDTO() throws Exception {
        Promocion promocion = promociones.saveAndFlush(Promocion.builder().nombre("Prueba catálogo")
                .tipo(TipoPromocion.MANUAL).minDescuento(10).activa(true).build());

        mvc.perform(get("/api/v1/promociones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].idPromocion", hasItem(promocion.getIdPromocion().intValue())))
                .andExpect(jsonPath("$[*].activa", everyItem(is(true))))
                .andExpect(jsonPath("$[*].ticket").isEmpty());
    }

    @Test
    void creaAbonadoSinCuentaYRechazaMatriculaDuplicada() throws Exception {
        String alta = """
                {"nombre":"Prueba HTTP","email":"prueba-http@example.com","matricula":"9902TST",
                 "fechaIni":"2026-11-01","fechaFin":"2026-11-30"}
                """;
        mvc.perform(post("/api/v1/abonados").contentType(MediaType.APPLICATION_JSON).content(alta))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idAbonado").isNumber())
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.contrasena").doesNotExist())
                .andExpect(jsonPath("$.tickets").doesNotExist());

        assertTrue(abonados.existsByMatricula("9902TST"));
        assertNull(abonados.findByMatricula("9902TST").orElseThrow().getUsuario());
        mvc.perform(post("/api/v1/abonados").contentType(MediaType.APPLICATION_JSON).content(alta))
                .andExpect(status().isConflict());
    }

    @Test
    void usuarioInexistenteDevuelve404SinCrearAbonado() throws Exception {
        long cantidad = abonados.count();
        mvc.perform(post("/api/v1/abonados").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nombre":"Prueba HTTP","email":"prueba-http@example.com","matricula":"9903TST",
                         "fechaIni":"2026-11-01","fechaFin":"2026-11-30","idUsuario":9223372036854775807}
                        """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("No existe el usuario indicado"));

        assertEquals(cantidad, abonados.count());
        assertFalse(abonados.existsByMatricula("9903TST"));
    }

    @Test
    void informesSerializanLasProyeccionesExistentes() throws Exception {
        mvc.perform(get("/api/v1/informes/recaudacion")
                        .param("desde", "2020-01-01T00:00:00").param("hasta", "2099-12-31T23:59:59"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
        mvc.perform(get("/api/v1/informes/ocupacion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void recursosYRelacionesInexistentesDevuelven404() throws Exception {
        mvc.perform(get("/api/v1/tickets/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(patch("/api/v1/plazas/{id}/estado", Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"LIBRE\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/tickets/{id}/descuentos", Long.MAX_VALUE)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"idPromocion\":9223372036854775807}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Relación no encontrada"));
    }

    @Test
    void matriculaSinTicketActivoDevuelve404() throws Exception {
        mvc.perform(get("/api/v1/tickets/9904TST/importe"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9904TST\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void validacionDeDTODevuelveErroresPorCampo() throws Exception {
        mvc.perform(post("/api/v1/abonados").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"email\":\"incorrecto\",\"matricula\":\"12345678\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errores.nombre").exists())
                .andExpect(jsonPath("$.errores.email").exists())
                .andExpect(jsonPath("$.errores.matricula").exists())
                .andExpect(jsonPath("$.errores.fechaIni").exists())
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void cuerposInvalidosNoLleganAlServicio() throws Exception {
        mvc.perform(post("/api/v1/tickets/entrada").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Cuerpo no válido"));
        mvc.perform(post("/api/v1/tickets/entrada").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"matricula\":\"9905TST\",\"tipo\":\"INEXISTENTE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/tickets/pagar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.matricula").exists());
        assertFalse(tickets.existsByMatriculaAndEstado("9905TST", EstadoTicket.ACTIVO));
    }

    @Test
    void validaDTOsTambienEnRutasConIdentificador() throws Exception {
        mvc.perform(patch("/api/v1/plazas/1/estado").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.estado").exists());
        mvc.perform(post("/api/v1/tickets/1/descuentos").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.idPromocion").exists());
    }

    @Test
    void parametrosInvalidosDevuelven400() throws Exception {
        mvc.perform(get("/api/v1/plazas").param("tipo", "INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("tipo")));
        mvc.perform(get("/api/v1/tickets").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/tickets").param("size", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/tickets/-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fechasDeInformeSeValidan() throws Exception {
        mvc.perform(get("/api/v1/informes/recaudacion"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("desde")));
        mvc.perform(get("/api/v1/informes/recaudacion").param("desde", "incorrecta")
                        .param("hasta", "2026-11-30T23:59:59"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/informes/recaudacion").param("desde", "2026-11-30T23:59:59")
                        .param("hasta", "2026-11-01T00:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El intervalo de fechas no es válido"));
    }

    @Test
    void rutasRegistradasCoincidenConLasOperacionesDisponibles() {
        Set<String> rutas = new HashSet<>();
        handlerMapping.getHandlerMethods().forEach((mapping, metodo) -> {
            if (metodo.getBeanType().getPackageName().equals("es.safareyes.parkingapp.controladores")) {
                mapping.getMethodsCondition().getMethods().forEach(verbo ->
                        mapping.getPatternValues().forEach(ruta -> assertTrue(rutas.add(verbo + " " + ruta))));
            }
        });

        assertEquals(Set.of(
                "GET /api/v1/plazas", "POST /api/v1/plazas", "GET /api/v1/plazas/disponibilidad", "PATCH /api/v1/plazas/{id}/estado",
                "GET /api/v1/tarifas/vigente", "POST /api/v1/tarifas", "POST /api/v1/tickets/entrada",
                "GET /api/v1/tickets/{matricula}/importe", "POST /api/v1/tickets/{id}/descuentos",
                "POST /api/v1/tickets/pagar", "GET /api/v1/tickets", "GET /api/v1/tickets/{id}",
                "GET /api/v1/promociones", "POST /api/v1/abonados", "GET /api/v1/informes/recaudacion",
                "GET /api/v1/informes/ocupacion", "POST /api/v1/auth/registro", "POST /api/v1/auth/login"), rutas);
    }

    private Plaza crearPlaza(EstadoPlaza estado) {
        return plazas.saveAndFlush(Plaza.builder().numero(9900).planta(-3)
                .tipo(TipoPlaza.ELECTRICA).estado(estado).build());
    }

    private Tarifa crearTarifaActual() {
        return tarifas.saveAndFlush(Tarifa.builder().precioPorMinuto(new BigDecimal("0.1000"))
                .minCortesia(5).topeMaximo(new BigDecimal("20.00")).fechaAplica(LocalDate.now()).build());
    }
}
