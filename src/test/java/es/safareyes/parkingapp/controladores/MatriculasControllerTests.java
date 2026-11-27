package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import es.safareyes.parkingapp.validaciones.MatriculaValida;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@PruebaIntegracion
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class MatriculasControllerTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ITicketRepository tickets;
    @Autowired
    private IPlazaRepository plazas;
    @Autowired
    private IAbonadoRepository abonados;
    @Autowired
    private ITarifaRepository tarifas;

    @Test
    void entradaConsultaYPagoAceptanMinusculas() throws Exception {
        prepararTarifa();
        crearPlazaElectrica(9910);

        postJson("/api/v1/tickets/entrada", entrada("\"1234bcd\"", "ELECTRICA"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matricula").value("1234BCD"));

        assertTrue(tickets.existsByMatriculaAndEstado("1234BCD", EstadoTicket.ACTIVO));
        mvc.perform(get("/api/v1/tickets/1234bCd/importe"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matricula").value("1234BCD"));
        postJson("/api/v1/tickets/pagar", "{\"matricula\":\"1234bcd\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matricula").value("1234BCD"))
                .andExpect(jsonPath("$.estado").value("PAGADO"));

        assertFalse(tickets.existsByMatriculaAndEstado("1234BCD", EstadoTicket.ACTIVO));
        mvc.perform(get("/api/v1/tickets/1234bcd/importe"))
                .andExpect(status().isNotFound());
    }

    @Test
    void laMismaMatriculaConOtraCapitalizacionNoOcupaOtraPlaza() throws Exception {
        prepararTarifa();
        Plaza primera = crearPlazaElectrica(9910);
        Plaza segunda = crearPlazaElectrica(9911);
        long inicial = tickets.count();

        postJson("/api/v1/tickets/entrada", entrada("\"5678FGH\"", "ELECTRICA"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plaza.idPlaza").value(primera.getIdPlaza()));
        postJson("/api/v1/tickets/entrada", entrada("\"5678fgh\"", "ELECTRICA"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("La matrícula ya tiene un ticket activo"));

        assertEquals(inicial + 1, tickets.count());
        assertEquals(EstadoPlaza.OCUPADA, plazas.findById(primera.getIdPlaza()).orElseThrow().getEstado());
        assertEquals(EstadoPlaza.LIBRE, plazas.findById(segunda.getIdPlaza()).orElseThrow().getEstado());
    }

    @Test
    void guardaElAbonadoEnMayusculasYDetectaLaMatriculaDuplicada() throws Exception {
        long inicial = abonados.count();
        postJson("/api/v1/abonados", altaAbonado("\"3456jkl\"", "matricula@example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matricula").value("3456JKL"));
        postJson("/api/v1/abonados", altaAbonado("\"3456JKL\"", "otro-abonado@example.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un abonado con esa matrícula"));

        assertEquals(inicial + 1, abonados.count());
        assertTrue(abonados.existsByMatricula("3456JKL"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"123BCD", "12345BCD", "1234ABC", "1234BQD", "1234BÑD", "1234BC-",
            "B1234CD", "１２３４BCD", "1234BſD", "1234BCD "})
    void rechazaMatriculasInvalidasEnLosTresDTO(String matricula) throws Exception {
        Plaza plaza = crearPlazaElectrica(9910);
        long ticketsAntes = tickets.count();
        long abonadosAntes = abonados.count();
        String valor = objectMapper.writeValueAsString(matricula);
        String mensaje = matricula == null ? "La matrícula es obligatoria" : MatriculaValida.MENSAJE;

        validarErrorMatricula(postJson("/api/v1/tickets/entrada", entrada(valor, "ELECTRICA")), mensaje);
        validarErrorMatricula(postJson("/api/v1/tickets/pagar", "{\"matricula\":" + valor + "}"), mensaje);
        validarErrorMatricula(postJson("/api/v1/abonados", altaAbonado(valor, "matricula@example.com")), mensaje);

        assertEquals(ticketsAntes, tickets.count());
        assertEquals(abonadosAntes, abonados.count());
        assertEquals(EstadoPlaza.LIBRE, plazas.findById(plaza.getIdPlaza()).orElseThrow().getEstado());
    }

    @Test
    void validaLaMatriculaDeLaRutaYDelFiltroOpcional() throws Exception {
        validarErrorMatricula(mvc.perform(get("/api/v1/tickets/1234BAC/importe")), MatriculaValida.MENSAJE);
        validarErrorMatricula(mvc.perform(get("/api/v1/tickets").param("matricula", "1234")), MatriculaValida.MENSAJE);
        validarErrorMatricula(mvc.perform(get("/api/v1/tickets").param("matricula", "")), MatriculaValida.MENSAJE);
    }

    @Test
    void faltaDePlazasDevuelve422SinGuardarNiOcupar() throws Exception {
        prepararTarifa();
        Plaza libreDeOtroTipo = crearPlazaElectrica(9910);
        long inicial = tickets.count();

        postJson("/api/v1/tickets/entrada", entrada("\"6789MNP\"", "MOVILIDAD_REDUCIDA"))
                .andExpect(status().is(422))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No hay plazas disponibles del tipo solicitado"));

        assertEquals(inicial, tickets.count());
        assertEquals(EstadoPlaza.LIBRE, plazas.findById(libreDeOtroTipo.getIdPlaza()).orElseThrow().getEstado());
    }

    @Test
    void conflictoDeIntegridadRealDevuelveUnDetalleSeguro() throws Exception {
        String email = "duplicado-paso4@example.com";
        postJson("/api/v1/abonados", altaAbonado("\"7890RST\"", email)).andExpect(status().isCreated());
        postJson("/api/v1/abonados", altaAbonado("\"7890VWX\"", email))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Los datos están duplicados o no cumplen las restricciones de la base de datos"))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    private void validarErrorMatricula(ResultActions respuesta, String mensaje) throws Exception {
        respuesta.andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errores.matricula").value(mensaje));
    }

    private ResultActions postJson(String ruta, String cuerpo) throws Exception {
        return mvc.perform(post(ruta).contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private String entrada(String matriculaJson, String tipo) {
        return """
                {"matricula":%s,"tipo":"%s"}
                """.formatted(matriculaJson, tipo);
    }

    private String altaAbonado(String matriculaJson, String email) {
        return """
                {"nombre":"Prueba matrícula","email":"%s","matricula":%s,
                 "fechaIni":"2026-11-01","fechaFin":"2026-11-30"}
                """.formatted(email, matriculaJson);
    }

    private Plaza crearPlazaElectrica(int numero) {
        return plazas.saveAndFlush(Plaza.builder().numero(numero).planta(-3)
                .tipo(TipoPlaza.ELECTRICA).estado(EstadoPlaza.LIBRE).build());
    }

    private void prepararTarifa() {
        LocalDate hoy = LocalDate.now();
        if (tarifas.findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(hoy).isEmpty()) {
            tarifas.saveAndFlush(Tarifa.builder().precioPorMinuto(new BigDecimal("0.10"))
                    .minCortesia(5).topeMaximo(new BigDecimal("20.00")).fechaAplica(hoy).build());
        }
    }
}
