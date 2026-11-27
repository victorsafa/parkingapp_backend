package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.Rol;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@PruebaIntegracion
@AutoConfigureMockMvc
@Transactional
class AutenticacionTests {
    @Autowired MockMvc mvc;
    @Autowired IUsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper mapper;
    @Autowired JwtDecoder decoder;
    @Autowired JwtEncoder jwtEncoder;

    private void registrar(String rol) throws Exception {
        mvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Prueba\",\"email\":\"seguridad@example.test\",\"contrasena\":\"PruebaSegura123\",\"rol\":\"" + rol + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("rol").value("ABONADO"));
    }

    private String login() throws Exception {
        var respuesta = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"seguridad@example.test\",\"contrasena\":\"PruebaSegura123\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(respuesta.getResponse().getContentAsString()).get("token").asText();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "OPERADOR", "ABONADO"})
    void registroSiempreAbonado(String rol) throws Exception {
        registrar(rol);
        var usuario = usuarios.findByEmailIgnoreCase("seguridad@example.test").orElseThrow();
        assertEquals(Rol.ABONADO, usuario.getRol());
        assertTrue(encoder.matches("PruebaSegura123", usuario.getContrasena()));
        assertNull(usuario.getAbonado());
    }

    @Test void datosIncorrectos() throws Exception {
        mvc.perform(post("/api/v1/auth/registro").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("status").value(400));
    }

    @Test void loginYToken() throws Exception {
        registrar("ABONADO");
        var jwt = decoder.decode(login());
        assertEquals(3600, jwt.getExpiresAt().getEpochSecond() - jwt.getIssuedAt().getEpochSecond());
        assertEquals("ABONADO", jwt.getClaimAsString("rol"));
        assertFalse(jwt.getClaims().containsKey("contrasena"));
        assertEquals(usuarios.findByEmailIgnoreCase("seguridad@example.test").orElseThrow().getIdUsuario().toString(), jwt.getSubject());
    }

    @ParameterizedTest
    @ValueSource(strings = {"seguridad@example.test", "inexistente@example.test"})
    void credencialesIncorrectas(String email) throws Exception {
        registrar("ABONADO");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"contrasena\":\"incorrecta\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("detail").value("No se pudo autenticar la solicitud"));
    }

    @Test void sinToken() throws Exception {
        mvc.perform(get("/api/v1/tickets")).andExpect(status().isUnauthorized()).andExpect(jsonPath("status").value(401));
    }

    @Test void abonadoSinAccesoATicketsNiAdministracion() throws Exception {
        registrar("ABONADO");
        String token = login();
        mvc.perform(get("/api/v1/tickets").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0));
        for (String ruta : new String[]{"/api/v1/tickets/1", "/api/v1/plazas", "/api/v1/informes/ocupacion"}) {
            mvc.perform(get(ruta).header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("status").value(403));
        }
    }

    @Test void operadorConToken() throws Exception {
        registrar("ABONADO");
        var usuario = usuarios.findByEmailIgnoreCase("seguridad@example.test").orElseThrow();
        usuario.setRol(Rol.OPERADOR);
        usuarios.flush();
        String token = login();
        mvc.perform(get("/api/v1/plazas").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/informes/ocupacion").header("Authorization", "Bearer " + token)).andExpect(status().isForbidden());
    }

    @Test void tokenManipulado() throws Exception {
        registrar("ABONADO");
        String token = login();
        int inicio = token.lastIndexOf('.') + 1;
        token = token.substring(0, inicio) + (token.charAt(inicio) == 'A' ? 'B' : 'A') + token.substring(inicio + 1);
        mvc.perform(get("/api/v1/plazas").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test void tokenCaducado() throws Exception {
        var claims = JwtClaimsSet.builder().issuer("parkingapp").subject("1").claim("rol", "ADMIN")
                .issuedAt(Instant.now().minusSeconds(7200)).expiresAt(Instant.now().minusSeconds(3600)).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        mvc.perform(get("/api/v1/plazas").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test void tarifaPublica() throws Exception {
        var resultado = mvc.perform(get("/api/v1/tarifas/vigente")).andReturn();
        assertTrue(resultado.getResponse().getStatus() == 200 || resultado.getResponse().getStatus() == 404);
    }

    @Test void disponibilidadPublica() throws Exception {
        mvc.perform(get("/api/v1/plazas/disponibilidad")).andExpect(status().isOk());
    }
}
