package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.PerfilRequest;
import cl.agenciaproyecta.api.dto.UsuarioRequest;
import cl.agenciaproyecta.api.dto.UsuarioResponse;
import cl.agenciaproyecta.api.entity.Comuna;
import cl.agenciaproyecta.api.entity.Region;
import cl.agenciaproyecta.api.entity.Rol;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.mapper.UsuarioMapperImpl;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ComunaRepository;
import cl.agenciaproyecta.api.repository.RolRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private RolRepository rolRepository;
    @Mock
    private ComunaRepository comunaRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private BlogRepository blogRepository;
    @Mock
    private cl.agenciaproyecta.api.repository.PedidoRepository pedidoRepository;

    private UsuarioService service;

    @BeforeEach
    void crearService() {
        service = new UsuarioService(usuarioRepository, rolRepository,
                comunaRepository, passwordEncoder, new UsuarioMapperImpl(), blogRepository, pedidoRepository);
    }

    private static UsuarioRequest requestValido() {
        return new UsuarioRequest("6000000k", "Ana", "Pérez", "ana@correo.cl",
                "Clave12345", LocalDate.of(1990, 5, 20), "Calle Falsa 123",
                "+56912345678", 13101);
    }

    @Test
    void registraUnClienteConLaClaveEncriptada() {
        Region region = new Region();
        region.setId(13);
        region.setNombre("Metropolitana");
        Comuna comuna = new Comuna();
        comuna.setId(13101);
        comuna.setNombre("Santiago");
        comuna.setRegion(region);
        Rol cliente = new Rol();
        cliente.setId(3L);
        cliente.setNombre("CLIENTE");

        when(comunaRepository.findById(13101)).thenReturn(Optional.of(comuna));
        when(rolRepository.findByNombre("CLIENTE")).thenReturn(Optional.of(cliente));
        when(passwordEncoder.encode("Clave12345")).thenReturn("HASH");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        UsuarioResponse respuesta = service.registrar(requestValido());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario guardado = captor.getValue();

        assertEquals("HASH", guardado.getPasswordHash());
        assertEquals("6000000K", guardado.getRun());
        assertEquals("CLIENTE", guardado.getRol().getNombre());
        assertEquals("CLIENTE", respuesta.rol());
        assertEquals("6000000K", respuesta.run());
        assertEquals("Santiago", respuesta.comuna());
        assertEquals("Metropolitana", respuesta.region());
    }

    @Test
    void correoRepetidoLanzaReglaDeNegocio() {
        when(usuarioRepository.existsByCorreo("ana@correo.cl")).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.registrar(requestValido()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void runRepetidoLanzaReglaDeNegocio() {
        when(usuarioRepository.existsByRun("6000000K")).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.registrar(requestValido()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void comunaInexistenteLanzaRecursoNoEncontrado() {
        when(comunaRepository.findById(13101)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.registrar(requestValido()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void buscarUnUsuarioInexistenteLanzaRecursoNoEncontrado() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorId(99L));
    }

    @Test
    void buscarPorCorreoInexistenteLanzaRecursoNoEncontrado() {
        when(usuarioRepository.findByCorreo("nadie@correo.cl")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorCorreo("nadie@correo.cl"));
    }

    // ---- Perfil editable -------------------------------------------------------------------

    private static PerfilRequest perfilValido() {
        return new PerfilRequest("123456785", "Ana María", "Pérez Soto",
                LocalDate.of(1991, 6, 15), "Nueva Calle 456", "+56987654321", 13102);
    }

    private static Usuario usuarioExistente() {
        Region region = new Region();
        region.setId(13);
        region.setNombre("Metropolitana");

        Comuna comuna = new Comuna();
        comuna.setId(13101);
        comuna.setNombre("Santiago");
        comuna.setRegion(region);

        Rol cliente = new Rol();
        cliente.setId(3L);
        cliente.setNombre("CLIENTE");

        Usuario usuario = new Usuario();
        usuario.setId(7L);
        usuario.setRun("111111111");
        usuario.setNombre("Ana");
        usuario.setApellidos("Pérez");
        usuario.setCorreo("ana@correo.cl");
        usuario.setPasswordHash("HASH");
        usuario.setFechaNacimiento(LocalDate.of(1990, 5, 20));
        usuario.setDireccion("Calle 1");
        usuario.setTelefono("+56912345678");
        usuario.setRol(cliente);
        usuario.setComuna(comuna);
        usuario.setActivo(true);
        return usuario;
    }

    @Test
    void actualizarPerfilGuardaLosDatosSinTocarCorreoNiContrasenia() {
        Usuario usuario = usuarioExistente();

        Region region = new Region();
        region.setId(13);
        region.setNombre("Metropolitana");
        Comuna nuevaComuna = new Comuna();
        nuevaComuna.setId(13102);
        nuevaComuna.setNombre("Cerrillos");
        nuevaComuna.setRegion(region);

        when(usuarioRepository.findByCorreo("ana@correo.cl")).thenReturn(Optional.of(usuario));
        when(usuarioRepository.existsByRunAndIdNot("123456785", 7L)).thenReturn(false);
        when(comunaRepository.findById(13102)).thenReturn(Optional.of(nuevaComuna));
        when(usuarioRepository.save(usuario)).thenReturn(usuario);

        UsuarioResponse respuesta = service.actualizarPerfil("ana@correo.cl", perfilValido());

        assertEquals("123456785", usuario.getRun());
        assertEquals("Ana María", usuario.getNombre());
        assertEquals("Pérez Soto", usuario.getApellidos());
        assertEquals(LocalDate.of(1991, 6, 15), usuario.getFechaNacimiento());
        assertEquals("Nueva Calle 456", usuario.getDireccion());
        assertEquals("+56987654321", usuario.getTelefono());
        assertEquals(13102, usuario.getComuna().getId());

        // Datos que el perfil no puede cambiar
        assertEquals("ana@correo.cl", usuario.getCorreo());
        assertEquals("HASH", usuario.getPasswordHash());
        assertEquals("CLIENTE", usuario.getRol().getNombre());

        assertEquals("Cerrillos", respuesta.comuna());
        assertEquals("ana@correo.cl", respuesta.correo());
    }

    @Test
    void actualizarPerfilConRunDeOtroUsuarioLanzaReglaDeNegocio() {
        Usuario usuario = usuarioExistente();
        when(usuarioRepository.findByCorreo("ana@correo.cl")).thenReturn(Optional.of(usuario));
        when(usuarioRepository.existsByRunAndIdNot("123456785", 7L)).thenReturn(true);

        assertThrows(ReglaNegocioException.class,
                () -> service.actualizarPerfil("ana@correo.cl", perfilValido()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void actualizarPerfilConComunaInexistenteLanzaRecursoNoEncontrado() {
        Usuario usuario = usuarioExistente();
        when(usuarioRepository.findByCorreo("ana@correo.cl")).thenReturn(Optional.of(usuario));
        when(usuarioRepository.existsByRunAndIdNot("123456785", 7L)).thenReturn(false);
        when(comunaRepository.findById(13102)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.actualizarPerfil("ana@correo.cl", perfilValido()));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void actualizarPerfilDeUnUsuarioInexistenteLanzaRecursoNoEncontrado() {
        when(usuarioRepository.findByCorreo("nadie@correo.cl")).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.actualizarPerfil("nadie@correo.cl", perfilValido()));
    }
}
