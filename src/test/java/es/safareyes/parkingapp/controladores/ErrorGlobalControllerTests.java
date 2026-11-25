package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.TarifaMapper;
import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.servicios.TarifaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ErrorGlobalControllerTests {

    private TarifaService tarifaService;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        tarifaService = mock(TarifaService.class);
        mvc = MockMvcBuilders.standaloneSetup(new TarifaController(tarifaService, mock(TarifaMapper.class)))
                .setControllerAdvice(new ErrorGlobalController()).build();
    }

    @Test
    void elementoDuplicadoDevuelveProblemDetail409() throws Exception {
        when(tarifaService.obtenerTarifaVigente(any(LocalDate.class)))
                .thenThrow(new ElementoDuplicado("Ya existe ese elemento"));

        mvc.perform(get("/api/v1/tarifas/vigente"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Elemento duplicado"))
                .andExpect(jsonPath("$.detail").value("Ya existe ese elemento"));
    }

    @Test
    void errorDeIntegridadNoExponeSQLNiDatosInternos() throws Exception {
        when(tarifaService.obtenerTarifaVigente(any(LocalDate.class)))
                .thenThrow(new DataIntegrityViolationException("SQL interno: dato-privado@example.com"));

        mvc.perform(get("/api/v1/tarifas/vigente"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflicto de datos"))
                .andExpect(content().string(not(containsString("SQL interno"))))
                .andExpect(content().string(not(containsString("dato-privado@example.com"))));
    }
}
