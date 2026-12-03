package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BlogRequest;
import cl.agenciaproyecta.api.dto.BlogResponse;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.Imagen;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.mapper.BlogMapperImpl;
import cl.agenciaproyecta.api.repository.BlogImagenRepository;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ImagenRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BlogServiceGestionTest {

    @Mock
    private BlogRepository blogRepository;
    @Mock
    private ImagenRepository imagenRepository;
    @Mock
    private BlogImagenRepository blogImagenRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    private BlogService service;

    @BeforeEach
    void crearService() {
        service = new BlogService(blogRepository, imagenRepository, blogImagenRepository,
                usuarioRepository, new BlogMapperImpl());
    }

    private static Authentication sesion(String correo, String rol) {
        return new UsernamePasswordAuthenticationToken(correo, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    private static Blog blog() {
        Usuario autor = new Usuario();
        autor.setId(3L);
        autor.setNombre("Ana");
        autor.setCorreo("ana@correo.cl");
        Blog blog = new Blog();
        blog.setId(1L);
        blog.setTitulo("Mi blog");
        blog.setSlug("mi-blog");
        blog.setContenido("Contenido");
        blog.setVisible(true);
        blog.setPublicadoAt(LocalDateTime.now());
        blog.setUsuario(autor);
        return blog;
    }

    private static Imagen imagen(Long id) {
        Imagen imagen = new Imagen();
        imagen.setId(id);
        imagen.setRuta("/uploads/blog/" + id + ".jpg");
        return imagen;
    }

    @Test
    void eliminarBorraElBlogPeroNoLasImagenes() {
        Blog blog = blog();
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));

        service.eliminar(1L, sesion("ana@correo.cl", "VENDEDOR"));

        verify(blogRepository).delete(blog);
        verify(imagenRepository, never()).delete(any());
    }

    @Test
    void cualquierVendedorPuedeEliminarUnBlogAjeno() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog()));

        service.eliminar(1L, sesion("otro@correo.cl", "VENDEDOR"));

        verify(blogRepository).delete(any(Blog.class));
    }

    @Test
    void clienteNoPuedeEliminar() {
        assertThrows(AccessDeniedException.class,
                () -> service.eliminar(1L, sesion("cliente@correo.cl", "CLIENTE")));
        verify(blogRepository, never()).delete(any());
    }

    @Test
    void administradorPuedeEliminarBlogAjeno() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog()));

        service.eliminar(1L, sesion("admin@correo.cl", "ADMINISTRADOR"));

        verify(blogRepository).delete(any(Blog.class));
    }

    @Test
    void eliminarInexistenteDevuelve404() {
        when(blogRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.eliminar(9L, sesion("ana@correo.cl", "VENDEDOR")));
    }

    @Test
    void desactivarOcultaElBlog() {
        Blog blog = blog();
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(blogRepository.save(any(Blog.class))).thenAnswer(inv -> inv.getArgument(0));

        BlogResponse respuesta = service.desactivar(1L, sesion("ana@correo.cl", "VENDEDOR"));

        assertFalse(respuesta.visible());
    }

    @Test
    void activarVuelveAPublicarElBlog() {
        Blog blog = blog();
        blog.setVisible(false);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(blogRepository.save(any(Blog.class))).thenAnswer(inv -> inv.getArgument(0));

        assertTrue(service.activar(1L, sesion("ana@correo.cl", "VENDEDOR")).visible());
    }

    @Test
    void cualquierVendedorPuedeDesactivarUnBlogAjeno() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog()));
        when(blogRepository.save(any(Blog.class))).thenAnswer(inv -> inv.getArgument(0));

        assertFalse(service.desactivar(1L, sesion("otro@correo.cl", "VENDEDOR")).visible());
    }

    @Test
    void actualizarCambiaTituloYContenidoYConservaVisibilidad() {
        Blog blog = blog();
        blog.setVisible(false);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(blogRepository.save(any(Blog.class))).thenAnswer(inv -> inv.getArgument(0));

        BlogResponse respuesta = service.actualizar(1L,
                new BlogRequest("Nuevo", null, null, "Texto nuevo", null, null),
                sesion("ana@correo.cl", "VENDEDOR"));

        assertEquals("Nuevo", respuesta.titulo());
        assertEquals("Texto nuevo", respuesta.contenido());
        assertFalse(respuesta.visible());
    }

    @Test
    void actualizarConPortadaLaAgregaALaGaleria() {
        Blog blog = blog();
        Imagen portada = imagen(7L);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(portada));
        when(blogRepository.save(any(Blog.class))).thenAnswer(inv -> inv.getArgument(0));

        BlogResponse respuesta = service.actualizar(1L,
                new BlogRequest("Mi blog", null, null, "Contenido", true, 7L),
                sesion("ana@correo.cl", "VENDEDOR"));

        assertEquals(7L, respuesta.imagenPrincipal().id());
        assertEquals(1, respuesta.imagenes().size());
    }

    @Test
    void clienteNoPuedeActualizar() {
        assertThrows(AccessDeniedException.class, () -> service.actualizar(1L,
                new BlogRequest("x", null, null, "y", null, null),
                sesion("cliente@correo.cl", "CLIENTE")));
    }

    @Test
    void elListadoDeGestionDevuelveTodosLosBlogsIncluidosLosDesactivados() {
        Blog oculto = blog();
        oculto.setId(2L);
        oculto.setVisible(false);
        when(blogRepository.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(blog(), oculto)));

        var pagina = service.listarGestion(PageRequest.of(0, 20));

        assertEquals(2, pagina.contenido().size());
        assertTrue(pagina.contenido().get(0).visible());
        assertFalse(pagina.contenido().get(1).visible());
    }
}
