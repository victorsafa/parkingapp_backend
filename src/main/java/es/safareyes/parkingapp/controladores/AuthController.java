package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.dtos.LoginDTO;
import es.safareyes.parkingapp.dtos.RegistroUsuarioDTO;
import es.safareyes.parkingapp.dtos.TokenDTO;
import es.safareyes.parkingapp.dtos.UsuarioRegistradoDTO;
import es.safareyes.parkingapp.seguridad.JwtService;
import es.safareyes.parkingapp.servicios.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioRegistradoDTO registrar(@Valid @RequestBody RegistroUsuarioDTO dto) {
        return usuarioService.registrar(dto);
    }

    @PostMapping("/login")
    public ResponseEntity<TokenDTO> login(@Valid @RequestBody LoginDTO dto) {
        if (dto.contrasena().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Credenciales incorrectas");
        }
        var autenticacion = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(dto.email(), dto.contrasena()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new TokenDTO(jwtService.generar(autenticacion)));
    }
}
