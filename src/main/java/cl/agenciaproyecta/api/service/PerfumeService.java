package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.DuplicarPerfumeRequest;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfumeFiltro;
import cl.agenciaproyecta.api.dto.PerfumeRequest;
import cl.agenciaproyecta.api.dto.PerfumeResponse;
import cl.agenciaproyecta.api.dto.PresentacionResumen;
import cl.agenciaproyecta.api.entity.Categoria;
import cl.agenciaproyecta.api.entity.Etiqueta;
import cl.agenciaproyecta.api.entity.Marca;
import cl.agenciaproyecta.api.entity.Nota;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.entity.PerfumeImagen;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.mapper.PerfumeMapper;
import cl.agenciaproyecta.api.repository.CategoriaRepository;
import cl.agenciaproyecta.api.repository.EtiquetaRepository;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.repository.NotaRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.PerfumeSpecs;
import cl.agenciaproyecta.api.util.Clp;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PerfumeService {

    static final String GENERO = "GENERO";
    static final String FAMILIA = "FAMILIA";
    static final String DESCRIPTOR = "DESCRIPTOR";
    static final int STOCK_CRITICO_POR_DEFECTO = 3;

    private final PerfumeRepository perfumeRepository;
    private final PerfumeMapper perfumeMapper;
    private final MarcaRepository marcaRepository;
    private final CategoriaRepository categoriaRepository;
    private final EtiquetaRepository etiquetaRepository;
    private final NotaRepository notaRepository;

    // ------------------------------------------------------------------ escritura

    @Transactional
    public PerfumeResponse crear(PerfumeRequest request) {
        Marca marca = buscarMarca(request.marcaId());
        buscarCategoria(request.categoriaId());
        validarCodigoUnico(request.codigo(), null);

        Perfume perfume = perfumeMapper.toEntity(request);
        perfume.setSlug(generarSlug(request.slug(), marca.getNombre(), request.nombre(), request.ml(), null));
        perfume.setCodigo(request.codigo().trim());
        perfume.setMoneda(normalizarMoneda(request.moneda()));
        perfume.setActivo(request.activo() == null || request.activo());
        aplicarCamposComunes(perfume, request);
        aplicarEtiquetasYNotas(perfume, request);

        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} creado ({})", guardado.getId(), guardado.getCodigo());
        return toResponse(guardado, false);
    }

    @Transactional
    public PerfumeResponse actualizar(Long id, PerfumeRequest request) {
        Perfume perfume = buscar(id);
        Marca marca = buscarMarca(request.marcaId());
        buscarCategoria(request.categoriaId());
        validarCodigoUnico(request.codigo(), id);

        String slugActual = perfume.getSlug();
        String monedaActual = perfume.getMoneda();
        perfumeMapper.actualizar(request, perfume);
        // Editar sin enviar slug conserva el actual: cambiarlo rompería los enlaces a la ficha.
        boolean slugNuevo = request.slug() != null && !request.slug().isBlank();
        perfume.setSlug(slugNuevo
                ? generarSlug(request.slug(), marca.getNombre(), request.nombre(), request.ml(), id)
                : slugActual);
        perfume.setCodigo(request.codigo().trim());
        perfume.setMoneda(request.moneda() != null && !request.moneda().isBlank()
                ? normalizarMoneda(request.moneda())
                : monedaActual);
        if (request.activo() != null) {
            perfume.setActivo(request.activo());
        }
        aplicarCamposComunes(perfume, request);
        aplicarEtiquetasYNotas(perfume, request);

        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} actualizado", id);
        return toResponse(guardado, false);
    }

    /** Stock crítico, descuento/oferta y banderas: reglas del contrato 3.6 / 4.3 / 4.4. */
    private void aplicarCamposComunes(Perfume perfume, PerfumeRequest request) {
        perfume.setStockCritico(request.stockCritico() == null ? STOCK_CRITICO_POR_DEFECTO : request.stockCritico());
        // Un borrador sin precio no puede tener oferta: se ignora el descuento.
        int descuento = perfume.getPrecio() == null ? 0 : normalizarDescuento(request.descuento());
        perfume.setDescuento(descuento);
        perfume.setPrecioOferta(calcularPrecioOferta(perfume.getPrecio(), descuento));
        perfume.setDestacado(Boolean.TRUE.equals(request.destacado()));
        perfume.setNovedad(Boolean.TRUE.equals(request.novedad()));
    }

    @Transactional
    public PerfumeResponse cambiarEstado(Long id, boolean activo) {
        Perfume perfume = buscar(id);
        perfume.setActivo(activo);
        if (activo) perfume.setDeletedAt(null);
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} {}", id, activo ? "activado" : "desactivado");
        return toResponse(guardado, false);
    }

    @Transactional
    public void eliminar(Long id) {
        Perfume perfume = buscar(id);
        perfume.setActivo(false);
        perfume.setDeletedAt(LocalDateTime.now());
        perfumeRepository.save(perfume);
        log.info("Perfume {} eliminado (lógico)", id);
    }

    /**
     * Otra presentación del mismo perfume (4.5): copia la ficha (marca, categoría, etiquetas,
     * notas, descripción e imagen principal) con otro tamaño, precio y stock.
     * Convención: slug = {slug-base}-{ml}ml, código = {código-base}-{ml}.
     */
    @Transactional
    public PerfumeResponse duplicar(Long id, DuplicarPerfumeRequest request) {
        Perfume origen = buscar(id);
        int ml = request.ml();
        if (origen.getMl() != null && origen.getMl() == ml) {
            throw new ReglaNegocioException("El perfume ya es de " + ml + " ml");
        }
        boolean yaExiste = perfumeRepository
                .findByMarcaIdAndNombreIgnoreCaseAndIdNotAndActivoTrueAndDeletedAtIsNullOrderByMlAsc(
                        origen.getMarcaId(), origen.getNombre(), origen.getId())
                .stream().anyMatch(otro -> otro.getMl() != null && otro.getMl() == ml
                        && java.util.Objects.equals(generoDe(otro), generoDe(origen)));
        if (yaExiste) {
            throw new ReglaNegocioException("Ya existe una presentación de " + ml + " ml de este perfume");
        }

        String codigo = codigoBase(origen) + "-" + ml;
        validarCodigoUnico(codigo, null);

        Perfume copia = new Perfume();
        copia.setNombre(origen.getNombre());
        copia.setMarcaId(origen.getMarcaId());
        copia.setCategoriaId(origen.getCategoriaId());
        copia.setDescripcion(origen.getDescripcion());
        copia.setTemporada(origen.getTemporada());
        copia.setMoneda(origen.getMoneda());
        copia.setStockCritico(origen.getStockCritico());
        copia.setMl(ml);
        copia.setCodigo(codigo);
        copia.setPrecio(request.precio());
        copia.setStock(request.stock());
        copia.setDescuento(0);
        copia.setPrecioOferta(null);
        copia.setDestacado(false);
        copia.setNovedad(false);
        copia.setVistas(0);
        copia.setActivo(true);
        copia.setSlug(generarSlugUnico(slugBase(origen.getSlug()) + "-" + ml + "ml", null));
        copia.getEtiquetas().addAll(origen.getEtiquetas());
        copia.getNotas().addAll(origen.getNotas());
        origen.getImagenes().stream()
                .filter(rel -> PerfumeImagen.TIPO_PRINCIPAL.equals(rel.getTipo()))
                .findFirst()
                .ifPresent(rel -> {
                    PerfumeImagen portada = new PerfumeImagen();
                    portada.setPerfume(copia);
                    portada.setImagen(rel.getImagen());
                    portada.setTipo(PerfumeImagen.TIPO_PRINCIPAL);
                    portada.setOrden(0);
                    copia.getImagenes().add(portada);
                });

        Perfume guardado = perfumeRepository.save(copia);
        log.info("Perfume {} duplicado como {} ({} ml)", id, guardado.getId(), ml);
        return toResponse(guardado, true);
    }

    // ------------------------------------------------------------------ lectura

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarPublico(PerfumeFiltro filtro, Pageable pageable) {
        return listar(filtro, pageable, false);
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarGestion(PerfumeFiltro filtro, Pageable pageable) {
        return listar(filtro, pageable, true);
    }

    private PageResponse<PerfumeResponse> listar(PerfumeFiltro filtro, Pageable pageable, boolean gestion) {
        PerfumeFiltro criterios = filtro == null ? PerfumeFiltro.vacio() : filtro;
        // El orden lo define el filtro (parámetro "orden"), no el "sort" de Spring.
        Pageable sinOrden = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Page<Perfume> pagina = perfumeRepository.findAll(PerfumeSpecs.de(criterios, gestion), sinOrden);
        List<PerfumeResponse> contenido = toResponses(pagina.getContent(), false);
        return PageResponse.de(new PageImpl<>(contenido, sinOrden, pagina.getTotalElements()));
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarPublico(Long id) {
        Perfume perfume = perfumeRepository.findByIdAndActivoTrueAndDeletedAtIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", id));
        return toResponse(perfume, true);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarGestion(Long id) {
        return toResponse(buscar(id), true);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarPublicoPorSlug(String slug) {
        Perfume perfume = perfumeRepository.findBySlugAndActivoTrueAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", slug));
        return toResponse(perfume, true);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarGestionPorSlug(String slug) {
        Perfume perfume = perfumeRepository.findBySlug(slug)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", slug));
        return toResponse(perfume, true);
    }

    /** Incremento atómico en SQL: no toca @Version ni compite con ediciones del admin. */
    @Transactional
    public void registrarVista(String slug) {
        perfumeRepository.incrementarVistaPorSlug(slug);
    }

    // ------------------------------------------------------------------ validaciones y apoyo

    private Perfume buscar(Long id) {
        return perfumeRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", id));
    }

    private Marca buscarMarca(Long id) {
        return marcaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Marca", id));
    }

    private Categoria buscarCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Categoria", id));
    }

    private void validarCodigoUnico(String codigo, Long idActual) {
        String normalizado = codigo == null ? "" : codigo.trim();
        boolean existe = idActual == null
                ? perfumeRepository.existsByCodigo(normalizado)
                : perfumeRepository.existsByCodigoAndIdNot(normalizado, idActual);
        if (existe) throw new ReglaNegocioException("El código de perfume ya está registrado");
    }

    /**
     * Slug explícito o sugerido: "{marca} {nombre}" (como el seed) y, si ya existe,
     * "{...}-{ml}ml"; en último caso se agrega un sufijo numérico.
     */
    private String generarSlug(String slugPedido, String marca, String nombre, Integer ml, Long idActual) {
        if (slugPedido != null && !slugPedido.isBlank()) {
            return generarSlugUnico(SlugUtil.slugify(slugPedido), idActual);
        }
        String base = SlugUtil.slugify(marca + " " + nombre);
        if (base.isBlank()) base = "perfume";
        if (existeSlug(base, idActual) && ml != null) {
            base = base + "-" + ml + "ml";
        }
        return generarSlugUnico(base, idActual);
    }

    private String generarSlugUnico(String base, Long idActual) {
        String candidato = base;
        int sufijo = 2;
        while (existeSlug(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private boolean existeSlug(String slug, Long idActual) {
        return idActual == null
                ? perfumeRepository.existsBySlug(slug)
                : perfumeRepository.existsBySlugAndIdNot(slug, idActual);
    }

    /** "carolina-herrera-212-black-50ml" -> "carolina-herrera-212-black". */
    private static String slugBase(String slug) {
        return slug.replaceFirst("-\\d+ml$", "");
    }

    /** "PERF-001-50" (de 50 ml) -> "PERF-001". */
    private static String codigoBase(Perfume perfume) {
        String sufijo = "-" + perfume.getMl();
        String codigo = perfume.getCodigo();
        return codigo.endsWith(sufijo) ? codigo.substring(0, codigo.length() - sufijo.length()) : codigo;
    }

    /**
     * Género (exactamente 1) y familia (0..1) deben existir en etiqueta; descriptores y notas se
     * crean si no existen, normalizados y sin duplicar.
     */
    private void aplicarEtiquetasYNotas(Perfume perfume, PerfumeRequest request) {
        Set<Etiqueta> etiquetas = new HashSet<>();

        String generoNombre = request.genero() == null ? "" : request.genero().trim();
        etiquetas.add(etiquetaExistente(generoNombre, GENERO, "El género no existe: " + generoNombre));

        if (request.familia() != null && !request.familia().isBlank()) {
            String familiaNombre = request.familia().trim();
            etiquetas.add(etiquetaExistente(familiaNombre, FAMILIA, "La familia no existe: " + familiaNombre));
        }

        for (String descriptor : normalizarUnicos(request.descriptores(), true)) {
            etiquetas.add(etiquetaRepository.findByNombreIgnoreCaseAndTipo(descriptor, DESCRIPTOR)
                    .orElseGet(() -> crearDescriptor(descriptor)));
        }
        perfume.getEtiquetas().clear();
        perfume.getEtiquetas().addAll(etiquetas);

        List<Nota> notas = new ArrayList<>();
        Set<Long> yaAgregadas = new HashSet<>();
        for (String nombre : normalizarUnicos(request.notas(), false)) {
            Nota nota = notaRepository.findByNombreIgnoreCase(nombre).orElseGet(() -> crearNota(nombre));
            if (yaAgregadas.add(nota.getId())) {
                notas.add(nota);
            }
        }
        perfume.getNotas().clear();
        perfume.getNotas().addAll(notas);
    }

    private Etiqueta etiquetaExistente(String nombre, String tipo, String mensaje) {
        return etiquetaRepository.findByNombreIgnoreCaseAndTipo(nombre, tipo)
                .filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .orElseThrow(() -> new ReglaNegocioException(mensaje));
    }

    private Etiqueta crearDescriptor(String nombre) {
        Etiqueta nueva = new Etiqueta();
        nueva.setNombre(nombre);
        nueva.setTipo(DESCRIPTOR);
        nueva.setOrden(0);
        nueva.setActivo(true);
        return etiquetaRepository.save(nueva);
    }

    private Nota crearNota(String nombre) {
        Nota nueva = new Nota();
        nueva.setNombre(nombre);
        nueva.setSlug(generarSlugNota(nombre));
        return notaRepository.save(nueva);
    }

    private String generarSlugNota(String nombre) {
        String base = SlugUtil.slugify(nombre);
        if (base.isBlank()) base = "nota";
        String candidato = base;
        int sufijo = 2;
        while (notaRepository.findBySlug(candidato).isPresent()) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    /** Recorta, junta espacios, pasa a mayúsculas (descriptores) o minúsculas (notas) y quita repetidos. */
    static List<String> normalizarUnicos(List<String> valores, boolean mayusculas) {
        if (valores == null) return List.of();
        Map<String, String> unicos = new LinkedHashMap<>();
        for (String valor : valores) {
            if (valor == null || valor.isBlank()) continue;
            String limpio = valor.trim().replaceAll("\\s+", " ");
            limpio = mayusculas ? limpio.toUpperCase(Locale.ROOT) : limpio.toLowerCase(Locale.ROOT);
            unicos.putIfAbsent(limpio.toLowerCase(Locale.ROOT), limpio);
        }
        return new ArrayList<>(unicos.values());
    }

    // ------------------------------------------------------------------ respuestas

    private PerfumeResponse toResponse(Perfume perfume, boolean conPresentaciones) {
        return toResponses(List.of(perfume), conPresentaciones).get(0);
    }

    /** Resuelve marcas y categorías de toda la página con una consulta cada una (sin N+1). */
    private List<PerfumeResponse> toResponses(List<Perfume> perfumes, boolean conPresentaciones) {
        if (perfumes.isEmpty()) return List.of();
        Map<Long, String> marcas = marcaRepository
                .findAllById(perfumes.stream().map(Perfume::getMarcaId).distinct().toList())
                .stream().collect(Collectors.toMap(Marca::getId, Marca::getNombre));
        Map<Long, String> categorias = categoriaRepository
                .findAllById(perfumes.stream().map(Perfume::getCategoriaId).distinct().toList())
                .stream().collect(Collectors.toMap(Categoria::getId, Categoria::getNombre));
        return perfumes.stream()
                .map(p -> armarRespuesta(p, marcas.get(p.getMarcaId()), categorias.get(p.getCategoriaId()),
                        conPresentaciones ? otrasPresentaciones(p) : null))
                .toList();
    }

    private List<PresentacionResumen> otrasPresentaciones(Perfume perfume) {
        return perfumeRepository
                .findByMarcaIdAndNombreIgnoreCaseAndIdNotAndActivoTrueAndDeletedAtIsNullOrderByMlAsc(
                        perfume.getMarcaId(), perfume.getNombre(), perfume.getId())
                .stream()
                // Mismo nombre y marca pero igual tamaño es otro perfume (p. ej. versión hombre/mujer), no otra presentación.
                .filter(o -> !java.util.Objects.equals(o.getMl(), perfume.getMl()))
                .filter(o -> java.util.Objects.equals(generoDe(o), generoDe(perfume)))
                .map(o -> new PresentacionResumen(o.getId(), o.getSlug(), o.getMl(), Clp.entero(o.getPrecio()),
                        Clp.entero(precioOfertaVigente(o)), o.getStock()))
                .toList();
    }

    private static String generoDe(Perfume perfume) {
        return perfume.getEtiquetas().stream()
                .filter(e -> GENERO.equals(e.getTipo())).map(Etiqueta::getNombre).findFirst().orElse(null);
    }

    private static PerfumeResponse armarRespuesta(Perfume perfume, String marcaNombre, String categoriaNombre,
                                                  List<PresentacionResumen> otras) {
        ImagenResumen imagenPrincipal = perfume.getImagenes().stream()
                .filter(rel -> PerfumeImagen.TIPO_PRINCIPAL.equals(rel.getTipo()))
                .findFirst()
                .map(rel -> new ImagenResumen(rel.getImagen().getId(), rel.getImagen().getRuta(), rel.getImagen().getAlt()))
                .orElse(null);

        String genero = perfume.getEtiquetas().stream()
                .filter(e -> GENERO.equals(e.getTipo())).map(Etiqueta::getNombre).findFirst().orElse(null);
        String familia = perfume.getEtiquetas().stream()
                .filter(e -> FAMILIA.equals(e.getTipo())).map(Etiqueta::getNombre).findFirst().orElse(null);
        List<String> descriptores = perfume.getEtiquetas().stream()
                .filter(e -> DESCRIPTOR.equals(e.getTipo()))
                .map(Etiqueta::getNombre)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        List<String> notas = perfume.getNotas().stream().map(Nota::getNombre).toList();

        int stock = perfume.getStock() == null ? 0 : perfume.getStock();
        int stockCritico = perfume.getStockCritico() == null ? STOCK_CRITICO_POR_DEFECTO : perfume.getStockCritico();

        return new PerfumeResponse(
                perfume.getId(),
                perfume.getSlug(),
                perfume.getCodigo(),
                perfume.getNombre(),
                perfume.getDescripcion(),
                perfume.getMarcaId(),
                marcaNombre,
                perfume.getCategoriaId(),
                categoriaNombre,
                genero,
                familia,
                descriptores,
                notas,
                perfume.getMl(),
                Clp.entero(perfume.getPrecio()),
                perfume.getDescuento() == null ? 0 : perfume.getDescuento(),
                Clp.entero(precioOfertaVigente(perfume)),
                perfume.getMoneda(),
                stock,
                stockCritico,
                stock <= stockCritico,
                perfume.getTemporada(),
                Boolean.TRUE.equals(perfume.getDestacado()),
                Boolean.TRUE.equals(perfume.getNovedad()),
                perfume.getVistas() == null ? 0 : perfume.getVistas(),
                perfume.getActivo(),
                imagenPrincipal,
                otras);
    }

    /** null cuando descuento = 0 (contrato 3.1). */
    private static BigDecimal precioOfertaVigente(Perfume perfume) {
        return perfume.getDescuento() != null && perfume.getDescuento() > 0 ? perfume.getPrecioOferta() : null;
    }

    // ------------------------------------------------------------------ dinero

    /**
     * Regla de redondeo del frontend: max(9990, round(precio × (1 − descuento/100) / 1000) × 1000 − 10).
     * Se usa BigDecimal con HALF_UP (equivale a Math.round para positivos).
     */
    static BigDecimal calcularPrecioOferta(BigDecimal precio, Integer descuento) {
        if (precio == null || descuento == null || descuento <= 0) return null;
        BigDecimal factor = BigDecimal.valueOf(100 - descuento).movePointLeft(2);
        BigDecimal enMiles = precio.multiply(factor).divide(BigDecimal.valueOf(1000), 0, RoundingMode.HALF_UP);
        BigDecimal redondeado = enMiles.multiply(BigDecimal.valueOf(1000)).subtract(BigDecimal.TEN);
        return redondeado.max(BigDecimal.valueOf(9990)).setScale(2, RoundingMode.HALF_UP);
    }

    private static Integer normalizarDescuento(Integer descuento) {
        if (descuento == null) return 0;
        if (descuento < 0 || descuento > 90) throw new ReglaNegocioException("El descuento debe estar entre 0 y 90");
        return descuento;
    }

    private static String normalizarMoneda(String moneda) {
        if (moneda == null || moneda.isBlank()) return "CLP";
        return moneda.trim().toUpperCase(Locale.ROOT);
    }
}
