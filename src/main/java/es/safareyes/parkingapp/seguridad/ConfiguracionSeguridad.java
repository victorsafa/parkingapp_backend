package es.safareyes.parkingapp.seguridad;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.List;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;

@Configuration
@EnableMethodSecurity
public class ConfiguracionSeguridad {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UsuariosSeguridad usuarios, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(proveedor);
    }

    @Bean
    SecretKey claveJwt(@Value("${PARKINGAPP_JWT_SECRETO}") String secreto) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secreto);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("PARKINGAPP_JWT_SECRETO debe estar en Base64");
        }
        if (bytes.length < 32) {
            throw new IllegalArgumentException("PARKINGAPP_JWT_SECRETO debe contener al menos 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder codificadorJwt(SecretKey claveJwt) {
        return NimbusJwtEncoder.withSecretKey(claveJwt).algorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    JwtDecoder decodificadorJwt(SecretKey claveJwt) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(claveJwt)
                .macAlgorithm(MacAlgorithm.HS256).build();
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(JwtService.EMISOR),
                new JwtTimestampValidator(Duration.ZERO),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull)));
        return decodificador;
    }
    @Bean
    UrlBasedCorsConfigurationSource configuracionCors() {
        CorsConfiguration configuracion = new CorsConfiguration();

        configuracion.setAllowedOrigins(List.of("http://localhost:4200"));
        configuracion.setAllowedMethods(List.of("GET", "POST", "PATCH", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource origen = new UrlBasedCorsConfigurationSource();
        origen.registerCorsConfiguration("/api/**", configuracion);

        return origen;
    }
    @Bean
    SecurityFilterChain seguridadApi(HttpSecurity http, JwtDecoder decodificadorJwt, UsuariosSeguridad usuarios,
                                     @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errores) throws Exception {
        AuthenticationEntryPoint sinAutenticacion = (peticion, respuesta, error) -> {
            respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
            errores.resolveException(peticion, respuesta, null, error);
        };

        return http
                .cors(cors -> cors.configurationSource(configuracionCors())) 
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(rutas -> rutas
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/registro", "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/plazas/disponibilidad", "/api/v1/tarifas/vigente").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/plazas", "/api/v1/tarifas", "/api/v1/abonados").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/informes/recaudacion", "/api/v1/informes/ocupacion").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/tickets", "/api/v1/tickets/{id}").hasAnyRole("ADMIN", "OPERADOR", "ABONADO")
                        .requestMatchers(HttpMethod.GET, "/api/v1/plazas", "/api/v1/promociones", "/api/v1/tickets/{matricula}/importe").hasAnyRole("ADMIN", "OPERADOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/tickets/entrada", "/api/v1/tickets/pagar",
                                "/api/v1/tickets/{id}/descuentos").hasAnyRole("ADMIN", "OPERADOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/plazas/{id}/estado").hasAnyRole("ADMIN", "OPERADOR")
                        .anyRequest().denyAll())
                .exceptionHandling(configuracion -> configuracion
                        .authenticationEntryPoint(sinAutenticacion)
                        .accessDeniedHandler((peticion, respuesta, error) ->
                                errores.resolveException(peticion, respuesta, null, error)))
                .oauth2ResourceServer(configuracion -> configuracion
                        .authenticationEntryPoint(sinAutenticacion)
                        .jwt(jwt -> jwt.decoder(decodificadorJwt).jwtAuthenticationConverter(usuarios::autenticar)))
                .build();
    }
}
