package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.ImagenResponse;
import cl.agenciaproyecta.api.dto.TipoDueno;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.BlogImagen;
import cl.agenciaproyecta.api.entity.Imagen;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.BlogImagenRepository;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ImagenRepository;
import cl.agenciaproyecta.api.repository.PerfumeImagenRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImagenServiceGestionTest {

    @Mock
    private ImagenRepository imagenRepository;
    @Mock
    private BlogRepository blogRepository;
    @Mock
    private BlogImagenRepository blogImagenRepository;
    @Mock
    private PerfumeRepository perfumeRepository;
    @Mock
    private PerfumeImagenRepository perfumeImagenRepository;
    @Mock
    private AlmacenamientoService almacenamiento;

    private ImagenService service;

    @BeforeEach
    void crearService() {
        service = new ImagenService(imagenRepository, blogRepository, blogImagenRepository,
                perfumeRepository, perfumeImagenRepository, almacenamiento,
                new cl.agenciaproyecta.api.service.UrlImagenValidador(new cl.agenciaproyecta.api.config.AlmacenamientoProperties()));
    }

    private static Authentication sesion(String correo, String rol) {
        return new UsernamePasswordAuthenticationToken(correo, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    private static Blog blog(Long id, String correoAutor) {
        Usuario autor = new Usuario();
        autor.setCorreo(correoAutor);
        Blog blog = new Blog();
        blog.setId(id);
        blog.setUsuario(autor);
        return blog;
    }

    private static Imagen imagen(Long id) {
        Imagen imagen = new Imagen();
        imagen.setId(id);
        imagen.setRuta("/uploads/blog/" + id + ".jpg");
        return imagen;
    }

    private static BlogImagen relacion(Blog blog, Imagen imagen) {
        BlogImagen relacion = new BlogImagen();
        relacion.setBlog(blog);
        relacion.setImagen(imagen);
        relacion.setTipo(BlogImagen.TIPO_GALERIA);
        relacion.setOrden(0);
        return relacion;
    }

    // ---------- borrar ----------

    @Test
    void borraUnaImagenSinRelacionesYSuArchivo() {
        Imagen img = imagen(7L);
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.existsByImagenId(7L)).thenReturn(false);

        service.eliminar(7L);

        verify(imagenRepository).delete(img);
        verify(almacenamiento).eliminar("/uploads/blog/7.jpg");
    }

    @Test
    void noBorraUnaImagenQueEstaEnUnBlog() {
        Imagen img = imagen(7L);
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.existsByImagenId(7L)).thenReturn(true);

        assertThrows(ReglaNegocioException.class, () -> service.eliminar(7L));
        verify(imagenRepository, never()).delete(any());
        verify(almacenamiento, never()).eliminar(any());
    }

    @Test
    void borrarInexistenteDevuelve404() {
        when(imagenRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.eliminar(9L));
    }

    // ---------- desacoplar de todos ----------

    @Test
    void desacoplarDeTodosLimpiaTodasLasRelaciones() {
        Imagen img = imagen(7L);
        Blog b = blog(1L, "ana@correo.cl");
        BlogImagen r = relacion(b, img);
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.findByImagenId(7L)).thenReturn(List.of(r));

        ImagenResponse respuesta = service.desacoplarDeTodos(7L, sesion("admin@correo.cl", "ADMINISTRADOR"));

        assertTrue(respuesta.duenos().isEmpty());
        verify(blogImagenRepository).deleteAll(List.of(r));
        verify(imagenRepository, never()).delete(any());
    }

    @Test
    void vendedorDesacoplaDeTodosAunqueLosDuenosNoSeanSuyos() {
        Imagen img = imagen(7L);
        Blog ajeno = blog(1L, "otro@correo.cl");
        BlogImagen r = relacion(ajeno, img);
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.findByImagenId(7L)).thenReturn(List.of(r));

        ImagenResponse respuesta = service.desacoplarDeTodos(7L, sesion("ana@correo.cl", "VENDEDOR"));

        assertTrue(respuesta.duenos().isEmpty());
        verify(blogImagenRepository).deleteAll(List.of(r));
    }

    @Test
    void clienteNoPuedeDesacoplar() {
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(imagen(7L)));

        assertThrows(AccessDeniedException.class,
                () -> service.desacoplarDeTodos(7L, sesion("cliente@correo.cl", "CLIENTE")));
    }

    // ---------- desacoplar individual ----------

    @Test
    void desacoplaDeUnSoloBlogYDejaLosDemas() {
        Imagen img = imagen(7L);
        Blog b1 = blog(1L, "ana@correo.cl");
        Blog b2 = blog(2L, "ana@correo.cl");
        BlogImagen r1 = relacion(b1, img);
        BlogImagen r2 = relacion(b2, img);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(b1));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.findByBlogIdAndImagenId(1L, 7L)).thenReturn(Optional.of(r1));
        when(blogImagenRepository.findByImagenId(7L)).thenReturn(List.of(r2));

        ImagenResponse respuesta = service.desacoplarDe(7L, TipoDueno.BLOG, 1L,
                sesion("ana@correo.cl", "VENDEDOR"));

        assertEquals(1, respuesta.duenos().size());
        assertEquals(2L, respuesta.duenos().get(0).id());
        verify(blogImagenRepository).delete(r1);
    }

    @Test
    void desacoplarUnaImagenDelBlogLaEliminaDeLaGaleria() {
        Imagen img = imagen(7L);
        Blog b = blog(1L, "ana@correo.cl");
        BlogImagen r = relacion(b, img);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(b));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(blogImagenRepository.findByBlogIdAndImagenId(1L, 7L)).thenReturn(Optional.of(r));
        when(blogImagenRepository.findByImagenId(7L)).thenReturn(List.of());

        service.desacoplarDeBlog(1L, 7L, sesion("ana@correo.cl", "VENDEDOR"));

        verify(blogImagenRepository).delete(r);
    }

    @Test
    void desacoplarImagenQueNoEstaEnElBlogDevuelve404() {
        Blog b = blog(1L, "ana@correo.cl");
        when(blogRepository.findById(1L)).thenReturn(Optional.of(b));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(imagen(7L)));
        when(blogImagenRepository.findByBlogIdAndImagenId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> service.desacoplarDeBlog(1L, 7L, sesion("ana@correo.cl", "VENDEDOR")));
    }

    @Test
    void clienteNoDesacoplaDeBlog() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog(1L, "ana@correo.cl")));

        assertThrows(AccessDeniedException.class,
                () -> service.desacoplarDeBlog(1L, 7L, sesion("cliente@correo.cl", "CLIENTE")));
    }

    // ---------- reemplazar ----------

    @Test
    void reemplazaElArchivoConservandoLaCarpetaYBorraElAnterior() {
        Imagen img = imagen(7L);
        MockMultipartFile archivo = new MockMultipartFile("archivo", "n.png", "image/png", new byte[]{1});
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(almacenamiento.guardar(any(MultipartFile.class), eq("blog"))).thenReturn("/uploads/blog/nueva.png");
        when(imagenRepository.saveAndFlush(any(Imagen.class))).thenAnswer(inv -> inv.getArgument(0));

        ImagenResponse respuesta = service.reemplazar(7L, archivo, sesion("admin@correo.cl", "ADMINISTRADOR"));

        assertEquals("/uploads/blog/nueva.png", respuesta.ruta());
        verify(almacenamiento).eliminar("/uploads/blog/7.jpg");
    }

    @Test
    void siFallaLaBaseSeBorraElArchivoNuevo() {
        Imagen img = imagen(7L);
        MockMultipartFile archivo = new MockMultipartFile("archivo", "n.png", "image/png", new byte[]{1});
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(img));
        when(almacenamiento.guardar(any(MultipartFile.class), eq("blog"))).thenReturn("/uploads/blog/nueva.png");
        when(imagenRepository.saveAndFlush(any(Imagen.class))).thenThrow(new IllegalStateException("fallo"));

        assertThrows(IllegalStateException.class,
                () -> service.reemplazar(7L, archivo, sesion("admin@correo.cl", "ADMINISTRADOR")));
        verify(almacenamiento).eliminar("/uploads/blog/nueva.png");
        verify(almacenamiento, never()).eliminar("/uploads/blog/7.jpg");
    }
}
