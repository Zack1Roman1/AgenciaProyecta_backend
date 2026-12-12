package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.DuenoResponse;
import cl.agenciaproyecta.api.dto.ImagenResponse;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.dto.PageResponse;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImagenServiceTest {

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

    private static Usuario autor() {
        Usuario usuario = new Usuario();
        usuario.setId(3L);
        usuario.setNombre("Ana");
        usuario.setCorreo("ana@correo.cl");
        return usuario;
    }

    private static Blog blog(Long id) {
        Blog blog = new Blog();
        blog.setId(id);
        blog.setTitulo("Blog " + id);
        blog.setVisible(true);
        blog.setPublicadoAt(LocalDateTime.now());
        blog.setUsuario(autor());
        return blog;
    }

    private static Imagen imagen(Long id, String ruta) {
        Imagen imagen = new Imagen();
        imagen.setId(id);
        imagen.setRuta(ruta);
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

    @Test
    void subirRegistraLaImagenSinDueno() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "a.png", "image/png", new byte[]{1});
        when(almacenamiento.guardar(any(MultipartFile.class), eq("general"))).thenReturn("/uploads/general/x.png");
        when(imagenRepository.saveAndFlush(any(Imagen.class))).thenAnswer(inv -> {
            Imagen guardada = inv.getArgument(0);
            guardada.setId(9L);
            return guardada;
        });

        ImagenResponse respuesta = service.subir(archivo, "general");

        assertEquals(9L, respuesta.id());
        assertEquals("/uploads/general/x.png", respuesta.ruta());
        assertNull(respuesta.alt());
        assertTrue(respuesta.duenos().isEmpty());
    }

    @Test
    void subirBorraElArchivoSiLaBaseFalla() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "a.png", "image/png", new byte[]{1});
        when(almacenamiento.guardar(any(MultipartFile.class), eq("general"))).thenReturn("/uploads/general/x.png");
        when(imagenRepository.saveAndFlush(any(Imagen.class)))
                .thenThrow(new DataIntegrityViolationException("duplicada"));

        assertThrows(DataIntegrityViolationException.class, () -> service.subir(archivo, "general"));

        verify(almacenamiento).eliminar("/uploads/general/x.png");
    }

    @Test
    void buscarPorIdDevuelveTodosLosDuenos() {
        Imagen imagen = imagen(7L, "/uploads/blog/a.jpg");
        Blog b1 = blog(1L);
        Blog b4 = blog(4L);
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(imagen));
        when(blogImagenRepository.findByImagenId(7L))
                .thenReturn(List.of(relacion(b1, imagen), relacion(b4, imagen)));

        ImagenResponse respuesta = service.buscarPorId(7L);

        assertEquals(7L, respuesta.id());
        assertEquals("/uploads/blog/a.jpg", respuesta.ruta());
        assertEquals(List.of(
                new DuenoResponse("BLOG", 1L),
                new DuenoResponse("BLOG", 4L)), respuesta.duenos());
    }

    @Test
    void buscarPorIdInexistenteDevuelve404() {
        when(imagenRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.buscarPorId(99L));
    }

    @Test
    void listarDevuelvePaginaDeImagenes() {
        when(imagenRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(imagen(7L, "/uploads/blog/a.jpg"))));

        PageResponse<ImagenResponse> respuesta = service.listar(PageRequest.of(0, 20));

        assertEquals(1, respuesta.contenido().size());
        assertEquals(7L, respuesta.contenido().get(0).id());
    }

    @Test
    void listarPorBlogOrdenaPorId() {
        Blog blog = blog(1L);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(blogImagenRepository.findByBlogIdOrderByOrdenAscIdAsc(1L))
                .thenReturn(List.of(
                        relacion(blog, imagen(7L, "/uploads/blog/a.jpg")),
                        relacion(blog, imagen(2L, "/uploads/blog/b.jpg"))));

        List<ImagenResumen> imagenes = service.listarPorBlog(1L, null);

        assertEquals(List.of(7L, 2L), imagenes.stream().map(ImagenResumen::id).toList());
    }

    @Test
    void blogInvisibleNoExponeSusImagenesAlPublico() {
        Blog blog = blog(1L);
        blog.setVisible(false);
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));

        assertThrows(RecursoNoEncontradoException.class, () -> service.listarPorBlog(1L, null));
    }

    @Test
    void obtenerPortadaDevuelveNullCuandoNoTiene() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog(1L)));
        when(blogImagenRepository.findFirstByBlogIdAndTipoOrderByOrdenAscIdAsc(1L, BlogImagen.TIPO_PRINCIPAL))
                .thenReturn(Optional.empty());

        assertNull(service.obtenerPortada(1L, null));
    }

    @Test
    void obtenerPortadaDevuelveLaImagenPrincipal() {
        Blog blog = blog(1L);
        Imagen portada = imagen(7L, "/uploads/blog/a.jpg");
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(blogImagenRepository.findFirstByBlogIdAndTipoOrderByOrdenAscIdAsc(1L, BlogImagen.TIPO_PRINCIPAL))
                .thenReturn(Optional.of(relacion(blog, portada)));

        ImagenResumen portadaResumen = service.obtenerPortada(1L, null);

        assertEquals(7L, portadaResumen.id());
        assertEquals("/uploads/blog/a.jpg", portadaResumen.ruta());
    }

    @Test
    void subirImagenLaGuardaYLaAgregaALaGaleria() {
        Blog blog = blog(1L);
        MultipartFile archivo = new MockMultipartFile("archivo", "a.jpg", "image/jpeg", new byte[]{1});

        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(almacenamiento.guardar(any(MultipartFile.class), eq("blog")))
                .thenReturn("/uploads/blog/a.jpg");
        when(imagenRepository.saveAndFlush(any(Imagen.class))).thenAnswer(inv -> {
            Imagen imagen = inv.getArgument(0);
            imagen.setId(7L);
            return imagen;
        });
        when(blogImagenRepository.saveAndFlush(any(BlogImagen.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ImagenResponse respuesta = service.subirYAgregarABlog(1L, archivo,
                sesion("ana@correo.cl", "VENDEDOR"));

        assertEquals(7L, respuesta.id());
        assertEquals("/uploads/blog/a.jpg", respuesta.ruta());
        assertEquals(List.of(new DuenoResponse("BLOG", 1L)), respuesta.duenos());
    }

    @Test
    void siFallaLaBaseSeBorraElArchivoRecienSubido() {
        Blog blog = blog(1L);
        MultipartFile archivo = new MockMultipartFile("archivo", "a.jpg", "image/jpeg", new byte[]{1});

        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(almacenamiento.guardar(any(MultipartFile.class), eq("blog")))
                .thenReturn("/uploads/blog/a.jpg");
        when(imagenRepository.saveAndFlush(any(Imagen.class)))
                .thenThrow(new DataIntegrityViolationException("boom"));

        assertThrows(DataIntegrityViolationException.class,
                () -> service.subirYAgregarABlog(1L, archivo, sesion("ana@correo.cl", "VENDEDOR")));

        verify(almacenamiento).eliminar("/uploads/blog/a.jpg");
    }

    @Test
    void agregarImagenExistenteLaVinculaAlBlog() {
        Blog blog = blog(1L);
        Imagen imagen = imagen(7L, "/uploads/blog/a.jpg");

        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(imagen));
        when(blogImagenRepository.findByBlogIdAndImagenId(1L, 7L)).thenReturn(Optional.empty());
        when(blogImagenRepository.saveAndFlush(any(BlogImagen.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(blogImagenRepository.findByImagenId(7L))
                .thenReturn(List.of(relacion(blog, imagen)));

        ImagenResponse respuesta = service.agregarExistenteABlog(1L, 7L,
                sesion("ana@correo.cl", "VENDEDOR"));

        assertEquals(7L, respuesta.id());
        assertEquals(List.of(new DuenoResponse("BLOG", 1L)), respuesta.duenos());
    }

    @Test
    void agregarImagenDuplicadaDevuelve409() {
        Blog blog = blog(1L);
        Imagen imagen = imagen(7L, "/uploads/blog/a.jpg");

        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog));
        when(imagenRepository.findById(7L)).thenReturn(Optional.of(imagen));
        when(blogImagenRepository.findByBlogIdAndImagenId(1L, 7L))
                .thenReturn(Optional.of(relacion(blog, imagen)));

        assertThrows(ReglaNegocioException.class, () -> service.agregarExistenteABlog(1L, 7L,
                sesion("ana@correo.cl", "VENDEDOR")));
    }

    @Test
    void clienteNoPuedeAgregarImagenes() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog(1L)));

        assertThrows(AccessDeniedException.class, () -> service.agregarExistenteABlog(1L, 7L,
                sesion("cliente@correo.cl", "CLIENTE")));
    }

    @Test
    void blogInexistenteDevuelve404() {
        when(blogRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.agregarExistenteABlog(99L, 7L,
                sesion("ana@correo.cl", "VENDEDOR")));
    }

    @Test
    void imagenInexistenteDevuelve404() {
        when(blogRepository.findById(1L)).thenReturn(Optional.of(blog(1L)));
        when(imagenRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class, () -> service.agregarExistenteABlog(1L, 99L,
                sesion("ana@correo.cl", "VENDEDOR")));
    }
}
