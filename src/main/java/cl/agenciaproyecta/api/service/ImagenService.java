package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.DuenoResponse;
import cl.agenciaproyecta.api.dto.ImagenResponse;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.dto.ImagenUrlRequest;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.TipoDueno;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.BlogImagen;
import cl.agenciaproyecta.api.entity.Imagen;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.entity.PerfumeImagen;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.BlogImagenRepository;
import cl.agenciaproyecta.api.repository.BlogRepository;
import cl.agenciaproyecta.api.repository.ImagenRepository;
import cl.agenciaproyecta.api.repository.PerfumeImagenRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ImagenService {

    private static final String SUBCARPETA_BLOG = "blog";
    private static final String SUBCARPETA_PERFUME = "perfume";

    private final ImagenRepository imagenRepository;
    private final BlogRepository blogRepository;
    private final BlogImagenRepository blogImagenRepository;
    private final PerfumeRepository perfumeRepository;
    private final PerfumeImagenRepository perfumeImagenRepository;
    private final AlmacenamientoService almacenamiento;
    private final UrlImagenValidador urlImagenValidador;

    @Transactional(readOnly = true)
    public PageResponse<ImagenResponse> listar(Pageable pageable) {
        Page<Imagen> pagina = imagenRepository.findAll(pageable);
        return PageResponse.de(pagina.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public ImagenResponse buscarPorId(Long id) {
        Imagen imagen = imagenRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen", id));
        return toResponse(imagen);
    }

    @Transactional(readOnly = true)
    public List<ImagenResumen> listarPorBlog(Long idBlog, Authentication autenticacion) {
        buscarBlogVisible(idBlog, autenticacion);
        return blogImagenRepository.findByBlogIdOrderByOrdenAscIdAsc(idBlog).stream()
                .map(BlogImagen::getImagen)
                .map(this::toResumen)
                .toList();
    }

    /** Devuelve null cuando el blog no tiene portada (el controller responde 204). */
    @Transactional(readOnly = true)
    public ImagenResumen obtenerPortada(Long idBlog, Authentication autenticacion) {
        buscarBlogVisible(idBlog, autenticacion);
        return blogImagenRepository
                .findFirstByBlogIdAndTipoOrderByOrdenAscIdAsc(idBlog, BlogImagen.TIPO_PRINCIPAL)
                .map(BlogImagen::getImagen)
                .map(this::toResumen)
                .orElse(null);
    }

    /**
     * Sube un archivo y lo registra en imagen SIN dueño: después se asigna por id
     * (hoy a un blog con POST /api/blogs/{id}/imagenes/{idImagen}).
     */
    @Transactional
    public ImagenResponse subir(MultipartFile archivo, String subcarpeta) {
        String ruta = almacenamiento.guardar(archivo, subcarpeta);
        try {
            Imagen imagen = new Imagen();
            imagen.setRuta(ruta);
            imagen = imagenRepository.saveAndFlush(imagen);
            log.info("Imagen {} subida sin dueño ({})", imagen.getId(), subcarpeta);
            return toResponse(imagen, List.of());
        } catch (RuntimeException e) {
            // La base no guardó la fila: el archivo quedaría huérfano en uploads/.
            almacenamiento.eliminar(ruta);
            throw e;
        }
    }

    /**
     * Registra una imagen por URL externa (https). No se descarga: solo se guarda la referencia en
     * imagen.ruta. Si la URL ya estaba registrada se devuelve esa misma imagen.
     */
    @Transactional
    public ImagenResponse registrarUrl(ImagenUrlRequest request) {
        String url = urlImagenValidador.validar(request.url());
        String alt = request.alt() == null || request.alt().isBlank() ? null : request.alt().trim();
        Imagen existente = imagenRepository.findByRuta(url).orElse(null);
        if (existente != null) {
            return toResponse(existente);
        }
        Imagen imagen = new Imagen();
        imagen.setRuta(url);
        imagen.setAlt(alt);
        imagen = imagenRepository.saveAndFlush(imagen);
        log.info("Imagen {} registrada por URL externa", imagen.getId());
        return toResponse(imagen, List.of());
    }

    @Transactional
    public ImagenResponse subirYAgregarABlog(Long idBlog, MultipartFile archivo, Authentication autenticacion) {
        Blog blog = buscarBlog(idBlog);
        BlogAutorizacion.verificarPersonal(autenticacion);

        String ruta = almacenamiento.guardar(archivo, SUBCARPETA_BLOG);
        try {
            Imagen imagen = new Imagen();
            imagen.setRuta(ruta);
            imagen = imagenRepository.saveAndFlush(imagen);

            BlogImagen relacion = nuevaRelacion(blog, imagen);
            blogImagenRepository.saveAndFlush(relacion);

            log.info("Imagen {} subida al blog {}", imagen.getId(), idBlog);
            return toResponse(imagen, List.of(relacion));
        } catch (RuntimeException e) {
            // La base no guardó la fila: el archivo quedaría huérfano en uploads/.
            almacenamiento.eliminar(ruta);
            throw e;
        }
    }

    @Transactional
    public ImagenResponse agregarExistenteABlog(Long idBlog, Long idImagen, Authentication autenticacion) {
        Blog blog = buscarBlog(idBlog);
        BlogAutorizacion.verificarPersonal(autenticacion);

        Imagen imagen = imagenRepository.findById(idImagen)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen", idImagen));

        if (blogImagenRepository.findByBlogIdAndImagenId(idBlog, idImagen).isPresent()) {
            throw new ReglaNegocioException("La imagen ya está en la galería de este blog");
        }

        BlogImagen relacion = nuevaRelacion(blog, imagen);
        blogImagenRepository.saveAndFlush(relacion);

        log.info("Imagen {} agregada a la galería del blog {}", idImagen, idBlog);
        return toResponse(imagen, blogImagenRepository.findByImagenId(idImagen));
    }

    /**
     * Reemplaza el archivo de una imagen conservando su id y todas sus relaciones.
     * El archivo anterior se borra del disco solo cuando la transacción termina bien.
     */
    @Transactional
    public ImagenResponse reemplazar(Long id, MultipartFile archivo, Authentication autenticacion) {
        Imagen imagen = buscarImagen(id);
        BlogAutorizacion.verificarPersonal(autenticacion);

        String rutaAnterior = imagen.getRuta();
        String rutaNueva = almacenamiento.guardar(archivo, subcarpetaDe(rutaAnterior));
        try {
            imagen.setRuta(rutaNueva);
            imagenRepository.saveAndFlush(imagen);
        } catch (RuntimeException e) {
            almacenamiento.eliminar(rutaNueva);
            throw e;
        }
        eliminarArchivoTrasCommit(rutaAnterior);

        log.info("Imagen {} reemplazada", id);
        return toResponse(imagen);
    }

    /** Borra una imagen SIN relaciones. */
    @Transactional
    public void eliminar(Long id) {
        Imagen imagen = buscarImagen(id);

        if (blogImagenRepository.existsByImagenId(id) || perfumeImagenRepository.existsByImagenId(id)) {
            throw new ReglaNegocioException("La imagen está en uso; desacóplala antes de borrarla");
        }

        String ruta = imagen.getRuta();
        imagenRepository.delete(imagen);
        eliminarArchivoTrasCommit(ruta);
        log.info("Imagen {} eliminada", id);
    }

    /** Desacopla la imagen de TODOS sus dueños. La imagen sigue existiendo, libre. */
    @Transactional
    public ImagenResponse desacoplarDeTodos(Long id, Authentication autenticacion) {
        Imagen imagen = buscarImagen(id);
        BlogAutorizacion.verificarPersonal(autenticacion);

        List<BlogImagen> relaciones = blogImagenRepository.findByImagenId(id);
        blogImagenRepository.deleteAll(relaciones);
        List<PerfumeImagen> relacionesPerfume = perfumeImagenRepository.findByImagenId(id);
        perfumeImagenRepository.deleteAll(relacionesPerfume);

        log.info("Imagen {} desacoplada de todos sus dueños", id);
        return toResponse(imagen, List.of());
    }

    /** Desacopla la imagen de UN dueño (hoy solo blog). */
    @Transactional
    public ImagenResponse desacoplarDe(Long idImagen, TipoDueno tipo, Long idDueno, Authentication autenticacion) {
        return switch (tipo) {
            case BLOG -> desacoplarDeBlog(idDueno, idImagen, autenticacion);
            case PERFUME -> desacoplarDePerfume(idDueno, idImagen, autenticacion);
        };
    }

    /** Quita una imagen de un blog. Si era la portada, el blog queda sin portada. */
    @Transactional
    public ImagenResponse desacoplarDeBlog(Long idBlog, Long idImagen, Authentication autenticacion) {
        buscarBlog(idBlog);
        BlogAutorizacion.verificarPersonal(autenticacion);
        Imagen imagen = buscarImagen(idImagen);

        BlogImagen relacion = blogImagenRepository.findByBlogIdAndImagenId(idBlog, idImagen)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "Relación imagen-blog", idImagen + " en blog " + idBlog));

        blogImagenRepository.delete(relacion);
        log.info("Imagen {} desacoplada del blog {}", idImagen, idBlog);
        return toResponse(imagen, blogImagenRepository.findByImagenId(idImagen));
    }

    private static BlogImagen nuevaRelacion(Blog blog, Imagen imagen) {
        BlogImagen relacion = new BlogImagen();
        relacion.setBlog(blog);
        relacion.setImagen(imagen);
        relacion.setTipo(BlogImagen.TIPO_GALERIA);
        relacion.setOrden(0);
        return relacion;
    }

    /** /uploads/<subcarpeta>/<archivo> -> <subcarpeta>; cualquier otra forma cae en "general". */
    private static String subcarpetaDe(String ruta) {
        String[] partes = ruta.split("/");
        return partes.length >= 4 && "uploads".equals(partes[1]) ? partes[2] : "general";
    }

    /** El archivo se borra solo si la base confirmó el cambio; si no, se perdería una imagen que sigue en uso. */
    private void eliminarArchivoTrasCommit(String ruta) {
        if (ruta == null || !(ruta.startsWith("/uploads/") || almacenamiento.esPropia(ruta))) {
            return; // URL externa: nunca se intenta borrar lo que no es nuestro
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    borrarArchivo(ruta);
                }
            });
        } else {
            borrarArchivo(ruta);
        }
    }

    private void borrarArchivo(String ruta) {
        try {
            almacenamiento.eliminar(ruta);
        } catch (RuntimeException e) {
            log.warn("La base ya no referencia {} pero no se pudo borrar el archivo", ruta, e);
        }
    }

    private Imagen buscarImagen(Long id) {
        return imagenRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Imagen", id));
    }

    private Blog buscarBlog(Long idBlog) {
        return blogRepository.findById(idBlog)
                .orElseThrow(() -> new RecursoNoEncontradoException("Blog", idBlog));
    }

    private Blog buscarBlogVisible(Long idBlog, Authentication autenticacion) {
        Blog blog = buscarBlog(idBlog);
        if (!Boolean.TRUE.equals(blog.getVisible()) && !BlogAutorizacion.puedeVerBlogOculto(autenticacion)) {
            throw new RecursoNoEncontradoException("Blog", idBlog);
        }
        return blog;
    }

    private ImagenResumen toResumen(Imagen imagen) {
        return new ImagenResumen(imagen.getId(), imagen.getRuta(), imagen.getAlt());
    }

    private ImagenResponse toResponse(Imagen imagen) {
        return toResponse(imagen, blogImagenRepository.findByImagenId(imagen.getId()));
    }

    private ImagenResponse toResponse(Imagen imagen, Collection<BlogImagen> relaciones) {
        List<DuenoResponse> duenos = new java.util.ArrayList<>(relaciones.stream()
                .map(relacion -> new DuenoResponse("BLOG", relacion.getBlog().getId()))
                .toList());
        perfumeImagenRepository.findByImagenId(imagen.getId()).forEach(rel ->
                duenos.add(new DuenoResponse("PERFUME", rel.getPerfume().getId())));
        List<DuenoResponse> ordenados = duenos.stream()
                .distinct()
                .sorted(Comparator.comparing(DuenoResponse::tipo).thenComparing(DuenoResponse::id))
                .toList();

        return new ImagenResponse(imagen.getId(), imagen.getRuta(), imagen.getAlt(), ordenados);
    }

    // ------------------------------------------------------------------ perfumes

    @Transactional(readOnly = true)
    public List<ImagenResumen> listarPorPerfume(Long idPerfume) {
        buscarPerfumeVisible(idPerfume);
        return perfumeImagenRepository.findByPerfumeIdOrderByOrdenAscIdAsc(idPerfume).stream()
                .map(PerfumeImagen::getImagen)
                .map(this::toResumen)
                .toList();
    }

    @Transactional(readOnly = true)
    public ImagenResumen obtenerPortadaPerfume(Long idPerfume) {
        buscarPerfumeVisible(idPerfume);
        return perfumeImagenRepository
                .findFirstByPerfumeIdAndTipoOrderByOrdenAscIdAsc(idPerfume, PerfumeImagen.TIPO_PRINCIPAL)
                .map(PerfumeImagen::getImagen)
                .map(this::toResumen)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ImagenResumen> listarPorPerfumeGestion(Long idPerfume) {
        buscarPerfume(idPerfume);
        return perfumeImagenRepository.findByPerfumeIdOrderByOrdenAscIdAsc(idPerfume).stream()
                .map(PerfumeImagen::getImagen)
                .map(this::toResumen)
                .toList();
    }

    @Transactional
    public ImagenResponse subirYAgregarAPerfume(Long idPerfume, MultipartFile archivo, Authentication autenticacion) {
        Perfume perfume = buscarPerfume(idPerfume);
        BlogAutorizacion.verificarPersonal(autenticacion);
        String ruta = almacenamiento.guardar(archivo, SUBCARPETA_PERFUME);
        try {
            Imagen imagen = new Imagen();
            imagen.setRuta(ruta);
            imagen = imagenRepository.saveAndFlush(imagen);
            PerfumeImagen relacion = nuevaRelacionPerfume(perfume, imagen);
            perfumeImagenRepository.saveAndFlush(relacion);
            log.info("Imagen {} subida al perfume {}", imagen.getId(), idPerfume);
            return toResponse(imagen, List.of());
        } catch (RuntimeException e) {
            almacenamiento.eliminar(ruta);
            throw e;
        }
    }

    @Transactional
    public ImagenResponse agregarExistenteAPerfume(Long idPerfume, Long idImagen, Authentication autenticacion) {
        Perfume perfume = buscarPerfume(idPerfume);
        BlogAutorizacion.verificarPersonal(autenticacion);
        Imagen imagen = buscarImagen(idImagen);
        if (perfumeImagenRepository.findByPerfumeIdAndImagenId(idPerfume, idImagen).isPresent()) {
            throw new ReglaNegocioException("La imagen ya está en la galería de este perfume");
        }
        perfumeImagenRepository.saveAndFlush(nuevaRelacionPerfume(perfume, imagen));
        log.info("Imagen {} agregada al perfume {}", idImagen, idPerfume);
        return toResponse(imagen);
    }

    @Transactional
    public ImagenResponse desacoplarDePerfume(Long idPerfume, Long idImagen, Authentication autenticacion) {
        buscarPerfume(idPerfume);
        BlogAutorizacion.verificarPersonal(autenticacion);
        Imagen imagen = buscarImagen(idImagen);
        PerfumeImagen relacion = perfumeImagenRepository.findByPerfumeIdAndImagenId(idPerfume, idImagen)
                .orElseThrow(() -> new RecursoNoEncontradoException("Relación imagen-perfume", idImagen + " en perfume " + idPerfume));
        perfumeImagenRepository.delete(relacion);
        log.info("Imagen {} desacoplada del perfume {}", idImagen, idPerfume);
        return toResponse(imagen);
    }

    @Transactional
    public ImagenResponse asignarPortadaPerfume(Long idPerfume, Long idImagen, Authentication autenticacion) {
        Perfume perfume = buscarPerfume(idPerfume);
        BlogAutorizacion.verificarPersonal(autenticacion);
        Imagen imagen = buscarImagen(idImagen);
        PerfumeImagen portada = perfumeImagenRepository.findByPerfumeIdAndImagenId(idPerfume, idImagen)
                .orElseGet(() -> {
                    PerfumeImagen nueva = nuevaRelacionPerfume(perfume, imagen);
                    nueva.setTipo(PerfumeImagen.TIPO_PRINCIPAL);
                    return perfumeImagenRepository.saveAndFlush(nueva);
                });
        for (PerfumeImagen rel : perfumeImagenRepository.findByPerfumeIdOrderByOrdenAscIdAsc(idPerfume)) {
            rel.setTipo(rel.getImagen().getId().equals(idImagen) ? PerfumeImagen.TIPO_PRINCIPAL : PerfumeImagen.TIPO_GALERIA);
            perfumeImagenRepository.save(rel);
        }
        return toResponse(imagen);
    }

    private static PerfumeImagen nuevaRelacionPerfume(Perfume perfume, Imagen imagen) {
        PerfumeImagen relacion = new PerfumeImagen();
        relacion.setPerfume(perfume);
        relacion.setImagen(imagen);
        relacion.setTipo(PerfumeImagen.TIPO_GALERIA);
        relacion.setOrden(0);
        return relacion;
    }

    private Perfume buscarPerfume(Long idPerfume) {
        return perfumeRepository.findById(idPerfume)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", idPerfume));
    }

    private Perfume buscarPerfumeVisible(Long idPerfume) {
        Perfume perfume = buscarPerfume(idPerfume);
        if (!Boolean.TRUE.equals(perfume.getActivo()) || perfume.getDeletedAt() != null) {
            throw new RecursoNoEncontradoException("Perfume", idPerfume);
        }
        return perfume;
    }
}
