package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.dtos.RegistroUsuarioDTO;
import es.safareyes.parkingapp.dtos.UsuarioRegistradoDTO;
import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.modelos.Rol;
import es.safareyes.parkingapp.modelos.Usuario;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final IUsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UsuarioRegistradoDTO registrar(RegistroUsuarioDTO dto) {
        String email = dto.email().toLowerCase(Locale.ROOT);
        if (dto.contrasena().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña admite hasta 72 bytes");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new ElementoDuplicado("Ya existe una cuenta con ese correo electrónico");
        }
        Usuario usuario = usuarioRepository.save(Usuario.builder()
                .nombre(dto.nombre())
                .email(email)
                .contrasena(passwordEncoder.encode(dto.contrasena()))
                .rol(Rol.ABONADO)
                .activo(true)
                .build());
        return new UsuarioRegistradoDTO(usuario.getIdUsuario(), usuario.getNombre(), usuario.getEmail(), usuario.getRol());
    }

    public Optional<Usuario> buscarPorNombre(String nombre) {
        return usuarioRepository.findByNombre(nombre);
    }

    public boolean existePorNombre(String nombre) {
        return usuarioRepository.existsByNombre(nombre);
    }
}
