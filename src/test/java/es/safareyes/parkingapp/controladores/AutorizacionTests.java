package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.modelos.*;
import es.safareyes.parkingapp.servicios.*;
import es.safareyes.parkingapp.seguridad.JwtService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AutorizacionTests {
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JwtService jwt;
    @Autowired PasswordEncoder encoder;
    @Autowired PlazaService plazas;
    @Autowired TarifaService tarifas;
    @Autowired InformeService informes;
    @Autowired TicketService tickets;
    Usuario juan, maria;
    Ticket propio, ajeno;
    String clave;

    Usuario usuario(Rol rol) {
        var u = Usuario.builder().nombre("Prueba").email(java.util.UUID.randomUUID()+"@example.test")
                .contrasena(clave).activo(true).rol(rol).build();
        em.persist(u);
        return u;
    }
    String token(Usuario u) {
        return jwt.generar(new UsernamePasswordAuthenticationToken(u.getIdUsuario().toString(), null,
                AuthorityUtils.createAuthorityList("ROLE_"+u.getRol())));
    }
    Ticket ticket(Usuario u, String matricula, Tarifa tarifa, Plaza plaza) {
        var a = Abonado.builder().nombre("Prueba").email(u.getEmail()).usuario(u).matricula(matricula)
                .fechaIni(LocalDate.of(2020,1,1)).fechaFin(LocalDate.of(2020,2,1)).build();
        em.persist(a);
        var t = Ticket.builder().matricula(matricula).abonado(a).plaza(plaza).tarifa(tarifa)
                .estado(EstadoTicket.PAGADO).horaEntrada(LocalDateTime.of(2020,1,2,10,0))
                .horaSalida(LocalDateTime.of(2020,1,2,11,0)).importe(BigDecimal.ONE).importeDes(BigDecimal.ZERO).descuento(0).build();
        em.persist(t);
        return t;
    }
    @BeforeEach void datos() {
        clave=encoder.encode(java.util.UUID.randomUUID().toString());
        juan=usuario(Rol.ABONADO); maria=usuario(Rol.ABONADO);
        var p=Plaza.builder().numero(98765).planta(-1).tipo(TipoPlaza.NORMAL).estado(EstadoPlaza.LIBRE).build(); em.persist(p);
        var t=Tarifa.builder().fechaAplica(LocalDate.of(1900,1,1)).minCortesia(5).precioPorMinuto(new BigDecimal("0.05")).topeMaximo(new BigDecimal("20")).build();em.persist(t);
        propio=ticket(juan,"1234BCD",t,p);ajeno=ticket(maria,"5678FGH",t,p);em.flush();
    }
    String estadoDatos() {
        StringBuilder estado = new StringBuilder();
        for (String tabla : new String[]{"plazas", "tickets", "tarifas", "abonados", "promociones"}) {
            estado.append(em.createNativeQuery("select coalesce(jsonb_agg(to_jsonb(t) order by to_jsonb(t)::text)::text, '[]') from parkingapp." + tabla + " t", String.class).getSingleResult());
        }
        return estado.toString();
    }
    @Test void operacionesPermitidas() throws Exception {
        mvc.perform(post("/api/v1/plazas").header("Authorization", "Bearer " + token(usuario(Rol.ADMIN)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"numero\":98766,\"planta\":-1,\"tipo\":\"NORMAL\"}"))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/tickets/entrada").header("Authorization", "Bearer " + token(usuario(Rol.OPERADOR)))
                .contentType(MediaType.APPLICATION_JSON).content("{\"matricula\":\"7890JKL\",\"tipo\":\"NORMAL\"}"))
                .andExpect(status().isCreated());
        for (Rol rol : new Rol[]{Rol.ADMIN, Rol.OPERADOR}) {
            mvc.perform(get("/api/v1/tickets").header("Authorization", "Bearer " + token(usuario(rol))))
                    .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(3));
        }
    }
    static Stream<Object[]> permisos() {
        String[][] rutas={
            {"GET","/plazas","personal"},{"GET","/plazas/disponibilidad","publico"},
            {"POST","/plazas","admin"},{"PATCH","/plazas/999999/estado","personal"},
            {"GET","/tarifas/vigente","publico"},{"POST","/tarifas","admin"},
            {"POST","/tickets/entrada","personal"},{"GET","/tickets/9999ZZZ/importe","personal"},
            {"POST","/tickets/999999/descuentos","personal"},{"POST","/tickets/pagar","personal"},
            {"GET","/tickets","todos"},{"GET","/tickets/PROPIO","todos"},
            {"GET","/promociones","personal"},{"POST","/abonados","admin"},
            {"GET","/informes/recaudacion?desde=2020-01-01T00:00:00&hasta=2020-02-01T00:00:00","admin"},
            {"GET","/informes/ocupacion","admin"}};
        return Stream.of(rutas).flatMap(r -> Stream.of("ADMIN","OPERADOR","ABONADO","ANONIMO")
                .map(rol -> new Object[]{r[0],r[1],r[2],rol}));
    }
    @ParameterizedTest @MethodSource("permisos")
    void matrizHttp(String metodo,String ruta,String permiso,String rol) throws Exception {
        boolean publico=permiso.equals("publico");
        boolean permitido=publico || rol.equals("ADMIN") || (!rol.equals("ANONIMO") &&
                (permiso.equals("todos") || permiso.equals("personal") && rol.equals("OPERADOR")));
        String antes=estadoDatos();
        var peticion=request(HttpMethod.valueOf(metodo),"/api/v1"+ruta.replace("PROPIO",propio.getIdTicket().toString()))
                .contentType(MediaType.APPLICATION_JSON).content("{}");
        if(!rol.equals("ANONIMO")) peticion.header("Authorization","Bearer "+token(rol.equals("ABONADO")?juan:usuario(Rol.valueOf(rol))));
        int codigo=mvc.perform(peticion).andReturn().getResponse().getStatus();
        if(!permitido) assertEquals(rol.equals("ANONIMO")?401:403,codigo);
        else if(metodo.equals("GET")) assertEquals(ruta.contains("9999ZZZ")?404:200,codigo);
        else assertEquals(400,codigo);
        assertEquals(antes,estadoDatos());
    }
    @Test void propiedadYFiltros() throws Exception {
        String t=token(juan);
        mvc.perform(get("/api/v1/tickets").header("Authorization","Bearer "+t).param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1))
                .andExpect(jsonPath("content[0].idTicket").value(propio.getIdTicket()));
        mvc.perform(get("/api/v1/tickets").header("Authorization","Bearer "+t).param("matricula","5678FGH"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0));
        mvc.perform(get("/api/v1/tickets").header("Authorization","Bearer "+t).param("estado","PAGADO")
                .param("planta","-1").param("desde","2020-01-01T00:00:00").param("hasta","2020-02-01T00:00:00"))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(1));
        mvc.perform(get("/api/v1/tickets").header("Authorization","Bearer "+t).param("page","1").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("content.length()").value(0)).andExpect(jsonPath("totalElements").value(1));
        mvc.perform(get("/api/v1/tickets/"+propio.getIdTicket()).header("Authorization","Bearer "+t)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/tickets/"+ajeno.getIdTicket()).header("Authorization","Bearer "+t))
                .andExpect(status().isForbidden()).andExpect(jsonPath("status").value(403)).andExpect(jsonPath("matricula").doesNotExist());
        mvc.perform(get("/api/v1/tickets/"+propio.getIdTicket()).header("Authorization","Bearer "+token(maria))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/tickets").header("Authorization","Bearer "+token(usuario(Rol.ABONADO))))
                .andExpect(status().isOk()).andExpect(jsonPath("totalElements").value(0));
    }
    @Test void serviciosProtegidos() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(juan.getIdUsuario().toString(),null,AuthorityUtils.createAuthorityList("ROLE_ABONADO")));
        try {
            assertThrows(AccessDeniedException.class,()->plazas.crearPlaza(null));
            assertThrows(AccessDeniedException.class,()->tarifas.crearTarifa(null));
            assertThrows(AccessDeniedException.class,()->informes.obtenerOcupacionActual());
            assertThrows(AccessDeniedException.class,()->tickets.obtenerDetalle(ajeno.getIdTicket()));
            assertEquals(propio.getIdTicket(),tickets.obtenerDetalle(propio.getIdTicket()).getIdTicket());
        } finally {SecurityContextHolder.clearContext();}
    }
}
