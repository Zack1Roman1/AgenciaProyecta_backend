package cl.agenciaproyecta.api.security;

import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    // rol es LAZY: se lee dentro de la transacción
    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String correo) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

        // Las cuentas creadas solo con Google no tienen clave. Se usa un valor que nunca
        // coincide con una clave BCrypt para que el login con contraseña falle siempre.
        String clave = usuario.getPasswordHash() != null ? usuario.getPasswordHash() : "!";

        return User.builder()
                .username(usuario.getCorreo())
                .password(clave)
                .roles(usuario.getRol().getNombre()) // agrega el prefijo ROLE_: ROLE_CLIENTE
                .disabled(!usuario.getActivo())
                .build();
    }
}
