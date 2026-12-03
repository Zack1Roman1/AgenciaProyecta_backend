package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BlogGestionResponse;
import cl.agenciaproyecta.api.dto.BlogPublicoResponse;
import cl.agenciaproyecta.api.dto.BlogRequest;
import cl.agenciaproyecta.api.dto.BlogResponse;
import cl.agenciaproyecta.api.dto.BlogResumenResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.BlogImagen;
import cl.agenciaproyecta.api.entity.Imagen;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.mapper.BlogMapper;
import cl.agenciaproyecta.api.repository.BlogImagenRepository;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ImagenRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class BlogService {

    private final BlogRepository blogRepository;
    private final ImagenRepository imagenRepository;
    private final BlogImagenRepository blogImagenRepository;
    private final UsuarioRepository usuarioRepository;
    private final BlogMapper blogMapper;

    @Transactional
    public BlogResponse crear(BlogRequest request, String correoAutenticado) {
        Usuario autor = usuarioRepository.findByCorreo(correoAutenticado)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correoAutenticado));

        Blog blog = blogMapper.toEntity(request);
        blog.setUsuario(autor);
        blog.setVisible(request.visible() == null || request.visible());
        blog.setPublicadoAt(LocalDateTime.now());
        blog.setSlug(generarSlug(request.slug(), request.titulo(), null));

        if (request.imagenPrincipalId() != null) {
            agregarPortada(blog, buscarImagen(request.imagenPrincipalId()));
        }

        Blog guardado = blogRepository.save(blog);
        log.info("Blog {} creado por {}", guardado.getId(), correoAutenticado);
        return blogMapper.toResponse(guardado);
    }

    /** Lectura pública: nunca expone datos del autor. */
    @Transactional(readOnly = true)
    public BlogPublicoResponse buscarPorId(Long id, Authentication autenticacion) {
        Blog blog = blogRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Blog", id));

        // Un blog invisible se comporta como inexistente, salvo para el personal (administrador o vendedor).
        if (!Boolean.TRUE.equals(blog.getVisible()) && !BlogAutorizacion.puedeVerBlogOculto(autenticacion)) {
            throw new RecursoNoEncontradoException("Blog", id);
        }
        return blogMapper.toPublico(blog);
    }

    /** Detalle de gestión: incluye los datos del autor. Solo lo invoca personal. */
    @Transactional(readOnly = true)
    public BlogResponse buscarGestionPorId(Long id, Authentication autenticacion) {
        BlogAutorizacion.verificarPersonal(autenticacion);
        return blogMapper.toResponse(buscarBlog(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<BlogResumenResponse> listar(Pageable pageable) {
        Page<Blog> pagina = blogRepository.findByVisibleTrue(pageable);
        return PageResponse.de(pagina.map(blogMapper::toResumen));
    }

    /** Listado de gestión: todos los blogs, también los desactivados. */
    @Transactional(readOnly = true)
    public PageResponse<BlogGestionResponse> listarGestion(Pageable pageable) {
        return PageResponse.de(blogRepository.findAll(pageable).map(blogMapper::toGestion));
    }

    /**
     * Actualiza título y contenido. 'visible', 'descripcionCorta', 'slug' e
     * 'imagenPrincipalId' son opcionales: si no vienen se conservan los actuales.
     */
    @Transactional
    public BlogResponse actualizar(Long id, BlogRequest request, Authentication autenticacion) {
        BlogAutorizacion.verificarPersonal(autenticacion);
        Blog blog = buscarBlog(id);

        blog.setTitulo(request.titulo());
        blog.setContenido(request.contenido());
        if (request.descripcionCorta() != null) {
            blog.setDescripcionCorta(request.descripcionCorta());
        }
        if (request.slug() != null && !request.slug().isBlank()) {
            blog.setSlug(generarSlug(request.slug(), request.titulo(), id));
        }
        if (request.visible() != null) {
            blog.setVisible(request.visible());
        }
        if (request.imagenPrincipalId() != null) {
            asignarPortada(blog, buscarImagen(request.imagenPrincipalId()));
        }

        Blog guardado = blogRepository.save(blog);
        log.info("Blog {} actualizado", id);
        return blogMapper.toResponse(guardado);
    }

    @Transactional
    public BlogResponse desactivar(Long id, Authentication autenticacion) {
        return cambiarVisibilidad(id, false, autenticacion);
    }

    @Transactional
    public BlogResponse activar(Long id, Authentication autenticacion) {
        return cambiarVisibilidad(id, true, autenticacion);
    }

    /**
     * Borra el blog. Sus relaciones con imágenes desaparecen con él (cascade);
     * las imágenes quedan en el catálogo, sin ese dueño.
     */
    @Transactional
    public void eliminar(Long id, Authentication autenticacion) {
        BlogAutorizacion.verificarPersonal(autenticacion);
        Blog blog = buscarBlog(id);
        blogRepository.delete(blog);
        log.info("Blog {} eliminado", id);
    }

    @Transactional
    public BlogResponse asignarImagenPrincipal(Long idBlog, Long idImagen, Authentication autenticacion) {
        BlogAutorizacion.verificarPersonal(autenticacion);
        Blog blog = buscarBlog(idBlog);

        asignarPortada(blog, buscarImagen(idImagen));

        Blog guardado = blogRepository.save(blog);
        log.info("Blog {} cambió su portada a la imagen {}", idBlog, idImagen);
        return blogMapper.toResponse(guardado);
    }

    private BlogResponse cambiarVisibilidad(Long id, boolean visible, Authentication autenticacion) {
        BlogAutorizacion.verificarPersonal(autenticacion);
        Blog blog = buscarBlog(id);

        blog.setVisible(visible);
        Blog guardado = blogRepository.save(blog);
        log.info("Blog {} {}", id, visible ? "activado" : "desactivado");
        return blogMapper.toResponse(guardado);
    }

    /** Agrega la imagen a la galería si no estaba y la marca como portada. */
    private void asignarPortada(Blog blog, Imagen imagen) {
        BlogImagen portada = blog.getImagenes().stream()
                .filter(relacion -> relacion.getImagen().getId().equals(imagen.getId()))
                .findFirst()
                .orElseGet(() -> {
                    BlogImagen nueva = nuevaRelacion(blog, imagen, BlogImagen.TIPO_PRINCIPAL, blog.getImagenes().size());
                    blog.getImagenes().add(nueva);
                    return nueva;
                });

        for (BlogImagen relacion : blog.getImagenes()) {
            if (relacion != portada && BlogImagen.TIPO_PRINCIPAL.equals(relacion.getTipo())) {
                relacion.setTipo(BlogImagen.TIPO_GALERIA);
            }
        }
        portada.setTipo(BlogImagen.TIPO_PRINCIPAL);
    }

    private void agregarPortada(Blog blog, Imagen imagen) {
        blog.getImagenes().add(nuevaRelacion(blog, imagen, BlogImagen.TIPO_PRINCIPAL, 0));
    }

    private static BlogImagen nuevaRelacion(Blog blog, Imagen imagen, String tipo, int orden) {
        BlogImagen relacion = new BlogImagen();
        relacion.setBlog(blog);
        relacion.setImagen(imagen);
        relacion.setTipo(tipo);
        relacion.setOrden(orden);
        return relacion;
    }

    /** Usa el slug pedido o lo deriva del título, agregando sufijo si ya existe. */
    private String generarSlug(String slugPedido, String titulo, Long idActual) {
        String base = slugPedido != null && !slugPedido.isBlank()
                ? SlugUtil.slugify(slugPedido)
                : SlugUtil.slugify(titulo);
        if (base.isBlank()) {
            base = "blog";
        }

        String candidato = base;
        int sufijo = 2;
        while (idActual == null
                ? blogRepository.existsBySlug(candidato)
                : blogRepository.existsBySlugAndIdNot(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private Blog buscarBlog(Long id) {
        return blogRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Blog", id));
    }

    private Imagen buscarImagen(Long id) {
        return imagenRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen", id));
    }
}
