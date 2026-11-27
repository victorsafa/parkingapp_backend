package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@PruebaIntegracion
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
@Transactional
class AbonadosControllerTests {

    private static final String CLAVE_FICTICIA = "clave-ficticia-abonados";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private IAbonadoRepository abonados;
    @Autowired
    private IUsuarioRepository usuarios;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void asociaUnUsuarioExistenteSinModificarLasCuentas() throws Exception {
        long idUsuario = crearUsuario("principal");
        long idOtroUsuario = crearUsuario("otro");
        long cantidadUsuarios = usuarios.count();
        var usuarioAntes = datosUsuario(idUsuario);
        var otroUsuarioAntes = datosUsuario(idOtroUsuario);

        alta("9320BCD", "abonado-principal@example.com", Long.toString(idUsuario))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idAbonado").isNumber())
                .andExpect(jsonPath("$.idUsuario").value(idUsuario))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.contrasena").doesNotExist())
                .andExpect(content().string(not(containsString(CLAVE_FICTICIA))));

        Long usuarioGuardado = jdbc.queryForObject(
                "SELECT id_usuario FROM parkingapp.abonados WHERE matricula = ?", Long.class, "9320BCD");
        assertEquals(idUsuario, usuarioGuardado);
        assertEquals("9320BCD", abonados.findByUsuarioIdUsuario(idUsuario).orElseThrow().getMatricula());
        assertTrue(abonados.findByUsuarioIdUsuario(idOtroUsuario).isEmpty());
        assertEquals(cantidadUsuarios, usuarios.count());
        assertEquals(usuarioAntes, datosUsuario(idUsuario));
        assertEquals(otroUsuarioAntes, datosUsuario(idOtroUsuario));
    }

    @Test
    void permiteUnUsuarioNuloExplicito() throws Exception {
        alta("9321FGH", "abonado-sin-usuario@example.com", "null")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.idUsuario").isEmpty());

        assertNull(abonados.findByMatricula("9321FGH").orElseThrow().getUsuario());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.9", "\"1\"", "\"incorrecto\"", "true", "9223372036854775808"})
    void rechazaIdentificadoresIncorrectosSinGuardar(String idUsuario) throws Exception {
        long inicial = abonados.count();

        alta("9322BCD", "abonado-invalido@example.com", idUsuario)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        assertEquals(inicial, abonados.count());
        assertFalse(abonados.existsByMatricula("9322BCD"));
    }

    @Test
    void devuelve409SiElUsuarioYaTieneAbonado() throws Exception {
        String idUsuario = Long.toString(crearUsuario("ocupado"));
        alta("9323BCD", "abonado-primero@example.com", idUsuario).andExpect(status().isCreated());

        alta("9324BCD", "abonado-segundo@example.com", idUsuario)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Conflicto de datos"))
                .andExpect(jsonPath("$.exception").doesNotExist())
                .andExpect(content().string(not(containsString("abonados_id_usuario_key"))));
    }

    private ResultActions alta(String matricula, String email, String idUsuario) throws Exception {
        return mvc.perform(post("/api/v1/abonados").contentType(MediaType.APPLICATION_JSON).content("""
                {"nombre":"Abonado de prueba","email":"%s","matricula":"%s",
                 "fechaIni":"2026-11-26","fechaFin":"2026-12-26","idUsuario":%s}
                """.formatted(email, matricula, idUsuario)));
    }

    private long crearUsuario(String nombre) {
        return jdbc.queryForObject("""
                INSERT INTO parkingapp.usuarios (nombre, email, contrasena, rol, activo)
                VALUES (?, ?, ?, 'ABONADO', true) RETURNING id_usuario
                """, Long.class, nombre, "usuario-" + nombre + "-paso5@example.com", CLAVE_FICTICIA);
    }

    private Map<String, Object> datosUsuario(long idUsuario) {
        return jdbc.queryForMap("SELECT * FROM parkingapp.usuarios WHERE id_usuario = ?", idUsuario);
    }
}
