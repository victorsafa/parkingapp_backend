package es.safareyes.parkingapp.seguridad;

import es.safareyes.parkingapp.modelos.Usuario;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuariosSeguridad implements UserDetailsService {

    private final IUsuarioRepository usuarios;

    @Override
    public UserDetails loadUserByUsername(String email) {
        Usuario usuario = usuarios.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales incorrectas"));
        return User.withUsername(usuario.getIdUsuario().toString())
                .password(usuario.getContrasena())
                .roles(usuario.getRol().name())
                .disabled(!usuario.isActivo())
                .build();
    }

    public JwtAuthenticationToken autenticar(Jwt jwt) {
        long idUsuario;
        try {
            idUsuario = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new InvalidBearerTokenException("Token no válido");
        }
        Usuario usuario = usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new InvalidBearerTokenException("Token no válido"));
        String rol = usuario.getRol().name();
        if (!rol.equals(jwt.getClaimAsString("rol"))) {
            throw new InvalidBearerTokenException("Token no válido");
        }
        return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_" + rol));
    }
}
