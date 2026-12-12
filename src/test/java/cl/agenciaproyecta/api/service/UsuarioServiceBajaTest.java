package cl.agenciaproyecta.api.service;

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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceBajaTest {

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

    private static Usuario usuario(Long id, String correo, String rol) {
        Region region = new Region();
        region.setId(13);
        region.setNombre("Metropolitana");
        Comuna comuna = new Comuna();
        comuna.setId(13101);
        comuna.setNombre("Santiago");
        comuna.setRegion(region);
        Rol r = new Rol();
        r.setNombre(rol);

        Usuario u = new Usuario();
        u.setId(id);
        u.setRun("123456785");
        u.setNombre("Ana");
        u.setApellidos("Pérez");
        u.setCorreo(correo);
        u.setDireccion("Calle 1");
        u.setTelefono("+56912345678");
        u.setFechaNacimiento(LocalDate.of(1990, 5, 20));
        u.setPasswordHash("hash");
        u.setRol(r);
        u.setComuna(comuna);
        return u;
    }

    @Test
    void clienteDesactivaSuCuentaYNoSeBorra() {
        Usuario cliente = usuario(1L, "ana@correo.cl", "CLIENTE");
        when(usuarioRepository.findByCorreo("ana@correo.cl")).thenReturn(Optional.of(cliente));

        service.desactivarMiCuenta("ana@correo.cl");

        assertFalse(cliente.getActivo());
        verify(usuarioRepository).save(cliente);
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    void unVendedorNoPuedeUsarLaDesactivacionDeCliente() {
        when(usuarioRepository.findByCorreo("luis@correo.cl"))
                .thenReturn(Optional.of(usuario(2L, "luis@correo.cl", "VENDEDOR")));

        assertThrows(ReglaNegocioException.class, () -> service.desactivarMiCuenta("luis@correo.cl"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void administradorDesactivaUnVendedor() {
        Usuario vendedor = usuario(2L, "luis@correo.cl", "VENDEDOR");
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(vendedor));
        when(usuarioRepository.save(vendedor)).thenReturn(vendedor);

        UsuarioResponse r = service.desactivar(2L, "adm@correo.cl");

        assertFalse(r.activo());
        assertEquals("VENDEDOR", r.rol());
    }

    @Test
    void nadieSeDesactivaNiSeBorraASiMismo() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario(3L, "adm@correo.cl", "ADMINISTRADOR")));

        assertThrows(ReglaNegocioException.class, () -> service.desactivar(3L, "adm@correo.cl"));
        assertThrows(ReglaNegocioException.class, () -> service.eliminar(3L, "adm@correo.cl"));
        verify(usuarioRepository, never()).save(any());
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    void noSeDesactivaAlUltimoAdministradorActivo() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario(3L, "adm@correo.cl", "ADMINISTRADOR")));
        when(usuarioRepository.countByRolNombreAndActivoTrue("ADMINISTRADOR")).thenReturn(1L);

        assertThrows(ReglaNegocioException.class, () -> service.desactivar(3L, "otro@correo.cl"));
        assertThrows(ReglaNegocioException.class, () -> service.eliminar(3L, "otro@correo.cl"));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void administradorBorraUnUsuarioSinPedidosNiBlogs() {
        Usuario vendedor = usuario(2L, "luis@correo.cl", "VENDEDOR");
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(vendedor));
        when(pedidoRepository.existsByUsuarioId(2L)).thenReturn(false);
        when(blogRepository.existsByUsuarioId(2L)).thenReturn(false);

        service.eliminar(2L, "adm@correo.cl");

        verify(usuarioRepository).delete(vendedor);
        verify(usuarioRepository).flush();
    }

    @Test
    void noSeBorraUnUsuarioConBlogs() {
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario(2L, "luis@correo.cl", "VENDEDOR")));
        when(blogRepository.existsByUsuarioId(2L)).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.eliminar(2L, "adm@correo.cl"));
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    void noSeBorraUnUsuarioConPedidos() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario(1L, "ana@correo.cl", "CLIENTE")));
        when(pedidoRepository.existsByUsuarioId(1L)).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.eliminar(1L, "adm@correo.cl"));
        verify(usuarioRepository, never()).delete(any());
    }

    @Test
    void usuarioInexistenteDa404() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.eliminar(99L, "adm@correo.cl"));
        assertThrows(RecursoNoEncontradoException.class, () -> service.desactivar(99L, "adm@correo.cl"));
    }
}
