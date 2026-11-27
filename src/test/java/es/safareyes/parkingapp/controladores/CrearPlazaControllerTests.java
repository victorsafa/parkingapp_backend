package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class CrearPlazaControllerTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private IPlazaRepository plazas;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ObjectMapper objectMapper;

    private long cantidadInicial;
    private int numero;

    @BeforeTransaction
    void prepararNumeroDisponible() {
        cantidadInicial = plazas.count();
        numero = 9910;
        while (plazas.existsByNumeroAndPlanta(numero, -1)
                || plazas.existsByNumeroAndPlanta(numero, -2)
                || plazas.existsByNumeroAndPlanta(numero, -3)) {
            numero++;
        }
    }

    @AfterTransaction
    void comprobarRollback() {
        assertEquals(cantidadInicial, plazas.count());
        assertFalse(plazas.existsByNumeroAndPlanta(numero, -1));
        assertFalse(plazas.existsByNumeroAndPlanta(numero, -2));
        assertFalse(plazas.existsByNumeroAndPlanta(numero, -3));
    }

    @Test
    void creaPlazaYLaRecuperaDePostgreSQL() throws Exception {
        String respuesta = mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero":%d,"planta":-2,"tipo":"ELECTRICA","estado":"LIBRE"}
                                """.formatted(numero)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idPlaza").isNumber())
                .andExpect(jsonPath("$.numero").value(numero))
                .andExpect(jsonPath("$.planta").value(-2))
                .andExpect(jsonPath("$.tipo").value("ELECTRICA"))
                .andExpect(jsonPath("$.estado").value("LIBRE"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(respuesta).get("idPlaza").asLong();

        entityManager.flush();
        entityManager.clear();
        var plaza = plazas.findById(id).orElseThrow();
        assertEquals(numero, plaza.getNumero());
        assertEquals(-2, plaza.getPlanta());
        assertEquals(TipoPlaza.ELECTRICA, plaza.getTipo());
        assertEquals(EstadoPlaza.LIBRE, plaza.getEstado());
        assertEquals(cantidadInicial + 1, plazas.count());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, -2, -3})
    void aceptaLasTresPlantasValidas(int planta) throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":%d}".formatted(numero, planta)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.planta").value(planta));

        assertTrue(plazas.existsByNumeroAndPlanta(numero, planta));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, -4})
    void rechazaUnaPlantaIncorrecta(int planta) throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":%d}".formatted(numero, planta)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errores.planta").exists());

        assertEquals(cantidadInicial, plazas.count());
    }

    @Test
    void rechazaElMismoNumeroEnLaMismaPlanta() throws Exception {
        String alta = "{\"numero\":%d,\"planta\":-1}".formatted(numero);
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON).content(alta))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON).content(alta))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Elemento duplicado"))
                .andExpect(jsonPath("$.detail").value("Ya existe una plaza con ese número en la misma planta"));

        assertEquals(cantidadInicial + 1, plazas.count());
    }

    @Test
    void permiteElMismoNumeroEnOtraPlanta() throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":-1}".formatted(numero)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":-2}".formatted(numero)))
                .andExpect(status().isCreated());

        assertEquals(cantidadInicial + 2, plazas.count());
    }

    @Test
    void usaTipoNormalYEstadoLibrePorDefecto() throws Exception {
        String respuesta = mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":-1}".formatted(numero)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("NORMAL"))
                .andExpect(jsonPath("$.estado").value("LIBRE"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(respuesta).get("idPlaza").asLong();

        entityManager.flush();
        entityManager.clear();
        var plaza = plazas.findById(id).orElseThrow();
        assertEquals(TipoPlaza.NORMAL, plaza.getTipo());
        assertEquals(EstadoPlaza.LIBRE, plaza.getEstado());
    }

    @ParameterizedTest
    @ValueSource(strings = {"OCUPADA", "BLOQUEADA"})
    void noPermiteCrearUnaPlazaQueNoEsteLibre(String estado) throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":-1,\"estado\":\"%s\"}".formatted(numero, estado)))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.detail").value("Una plaza nueva debe empezar en estado LIBRE"));

        assertEquals(cantidadInicial, plazas.count());
    }

    @Test
    void exigeNumeroPositivoYPlanta() throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.numero").exists())
                .andExpect(jsonPath("$.errores.planta").exists());
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":0,\"planta\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.numero").exists());

        assertEquals(cantidadInicial, plazas.count());
    }

    @Test
    void rechazaUnTipoDesconocido() throws Exception {
        mvc.perform(post("/api/v1/plazas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numero\":%d,\"planta\":-1,\"tipo\":\"OTRA\"}".formatted(numero)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Cuerpo no válido"));

        assertEquals(cantidadInicial, plazas.count());
    }
}
