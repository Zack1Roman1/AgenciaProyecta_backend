package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfumeRequest;
import cl.agenciaproyecta.api.dto.PerfumeResponse;
import cl.agenciaproyecta.api.entity.Etiqueta;
import cl.agenciaproyecta.api.entity.Nota;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.mapper.PerfumeMapper;
import cl.agenciaproyecta.api.repository.CategoriaRepository;
import cl.agenciaproyecta.api.repository.EtiquetaRepository;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.repository.NotaRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PerfumeService {

    private final PerfumeRepository perfumeRepository;
    private final PerfumeMapper perfumeMapper;
    private final MarcaRepository marcaRepository;
    private final CategoriaRepository categoriaRepository;
    private final EtiquetaRepository etiquetaRepository;
    private final NotaRepository notaRepository;

    @Transactional
    public PerfumeResponse crear(PerfumeRequest request) {
        validarCodigoUnico(request.codigo(), null);
        Perfume perfume = perfumeMapper.toEntity(request);
        perfume.setSlug(generarSlug(request.slug(), request.nombre(), null));
        perfume.setCodigo(request.codigo().trim());
        perfume.setMoneda(normalizarMoneda(request.moneda()));
        perfume.setActivo(request.activo() == null || request.activo());
        perfume.setStockCritico(request.stockCritico() == null ? 3 : request.stockCritico());
        perfume.setDescuento(normalizarDescuento(request.descuento()));
        perfume.setPrecioOferta(calcularPrecioOferta(perfume.getPrecio(), perfume.getDescuento()));
        perfume.setDestacado(Boolean.TRUE.equals(request.destacado()));
        perfume.setNovedad(Boolean.TRUE.equals(request.novedad()));
        aplicarEtiquetasYNotas(perfume, request);
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} creado ({})", guardado.getId(), guardado.getCodigo());
        return toResponseEnriquecido(guardado);
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarPublico(String q, Long categoriaId, Long marcaId,
                                                       BigDecimal minPrecio,
                                                       BigDecimal maxPrecio,
                                                       Pageable pageable) {
        return PageResponse.de(perfumeRepository.buscar(vacioANull(q), categoriaId, marcaId, minPrecio, maxPrecio, true, false, pageable)
                .map(this::toResponseEnriquecido));
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarGestion(String q, Long categoriaId, Long marcaId,
                                                       BigDecimal minPrecio,
                                                       BigDecimal maxPrecio,
                                                       Boolean soloCriticos,
                                                       Pageable pageable) {
        return PageResponse.de(perfumeRepository.buscar(vacioANull(q), categoriaId, marcaId, minPrecio, maxPrecio, false,
                        Boolean.TRUE.equals(soloCriticos), pageable)
                .map(this::toResponseEnriquecido));
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarPublico(Long id) {
        Perfume perfume = perfumeRepository.findByIdAndActivoTrueAndDeletedAtIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", id));
        return toResponseEnriquecido(perfume);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarGestion(Long id) {
        return toResponseEnriquecido(buscar(id));
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarPublicoPorSlug(String slug) {
        Perfume perfume = perfumeRepository.findBySlugAndActivoTrueAndDeletedAtIsNull(slug)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", slug));
        return toResponseEnriquecido(perfume);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarGestionPorSlug(String slug) {
        Perfume perfume = perfumeRepository.findBySlug(slug)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", slug));
        return toResponseEnriquecido(perfume);
    }

    @Transactional
    public void registrarVista(String slug) {
        perfumeRepository.incrementarVistaPorSlug(slug);
    }

    @Transactional
    public PerfumeResponse actualizar(Long id, PerfumeRequest request) {
        Perfume perfume = buscar(id);
        validarCodigoUnico(request.codigo(), id);
        perfumeMapper.actualizar(request, perfume);
        perfume.setSlug(generarSlug(request.slug(), request.nombre(), id));
        perfume.setCodigo(request.codigo().trim());
        if (request.moneda() != null && !request.moneda().isBlank()) {
            perfume.setMoneda(normalizarMoneda(request.moneda()));
        }
        if (request.activo() != null) perfume.setActivo(request.activo());
        perfume.setStockCritico(request.stockCritico() == null ? 3 : request.stockCritico());
        perfume.setDescuento(normalizarDescuento(request.descuento()));
        perfume.setPrecioOferta(calcularPrecioOferta(perfume.getPrecio(), perfume.getDescuento()));
        perfume.setDestacado(Boolean.TRUE.equals(request.destacado()));
        perfume.setNovedad(Boolean.TRUE.equals(request.novedad()));
        aplicarEtiquetasYNotas(perfume, request);
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} actualizado", id);
        return toResponseEnriquecido(guardado);
    }

    @Transactional
    public PerfumeResponse cambiarEstado(Long id, boolean activo) {
        Perfume perfume = buscar(id);
        perfume.setActivo(activo);
        if (activo) perfume.setDeletedAt(null);
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} {}", id, activo ? "activado" : "desactivado");
        return toResponseEnriquecido(guardado);
    }

    @Transactional
    public void eliminar(Long id) {
        Perfume perfume = buscar(id);
        perfume.setActivo(false);
        perfume.setDeletedAt(LocalDateTime.now());
        perfumeRepository.save(perfume);
        log.info("Perfume {} eliminado (lógico)", id);
    }

    private Perfume buscar(Long id) {
        return perfumeRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Perfume", id));
    }

    private void validarCodigoUnico(String codigo, Long idActual) {
        String normalizado = codigo == null ? "" : codigo.trim();
        boolean existe = idActual == null
                ? perfumeRepository.existsByCodigo(normalizado)
                : perfumeRepository.existsByCodigoAndIdNot(normalizado, idActual);
        if (existe) throw new ReglaNegocioException("El código de perfume ya está registrado");
    }

    private String generarSlug(String slugPedido, String nombre, Long idActual) {
        String base = slugPedido != null && !slugPedido.isBlank() ? SlugUtil.slugify(slugPedido) : SlugUtil.slugify(nombre);
        if (base.isBlank()) base = "perfume";
        String candidato = base;
        int sufijo = 2;
        while (idActual == null ? perfumeRepository.existsBySlug(candidato) : perfumeRepository.existsBySlugAndIdNot(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private void aplicarEtiquetasYNotas(Perfume perfume, PerfumeRequest request) {
        Set<Etiqueta> etiquetas = new HashSet<>();
        // genero obligatorio
        String generoNombre = request.genero() == null ? "" : request.genero().trim();
        Etiqueta genero = etiquetaRepository.findByNombreIgnoreCaseAndTipo(generoNombre, "GENERO")
                .orElseThrow(() -> new ReglaNegocioException("El género no existe: " + generoNombre));
        etiquetas.add(genero);

        // familia opcional
        if (request.familia() != null && !request.familia().isBlank()) {
            Etiqueta familia = etiquetaRepository.findByNombreIgnoreCaseAndTipo(request.familia().trim(), "FAMILIA")
                    .orElseThrow(() -> new ReglaNegocioException("La familia no existe: " + request.familia().trim()));
            etiquetas.add(familia);
        }

        // descriptores (crear si no existen)
        if (request.descriptores() != null) {
            for (String d : request.descriptores()) {
                if (d == null || d.isBlank()) continue;
                String nombre = d.trim();
                Etiqueta desc = etiquetaRepository.findByNombreIgnoreCaseAndTipo(nombre, "DESCRIPTOR")
                        .orElseGet(() -> {
                            Etiqueta nueva = new Etiqueta();
                            nueva.setNombre(nombre);
                            nueva.setTipo("DESCRIPTOR");
                            nueva.setOrden(0);
                            nueva.setActivo(true);
                            return etiquetaRepository.save(nueva);
                        });
                etiquetas.add(desc);
            }
        }
        perfume.getEtiquetas().clear();
        perfume.getEtiquetas().addAll(etiquetas);

        // notas (crear si no existen)
        Set<Nota> notas = new LinkedHashSet<>();
        if (request.notas() != null) {
            for (String n : request.notas()) {
                if (n == null || n.isBlank()) continue;
                String nombre = n.trim();
                Nota nota = notaRepository.findByNombreIgnoreCase(nombre)
                        .orElseGet(() -> {
                            Nota nueva = new Nota();
                            nueva.setNombre(nombre);
                            nueva.setSlug(generarSlugNota(nombre));
                            return notaRepository.save(nueva);
                        });
                notas.add(nota);
            }
        }
        perfume.getNotas().clear();
        perfume.getNotas().addAll(notas);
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

    private PerfumeResponse toResponseEnriquecido(Perfume perfume) {
        String marcaNombre = marcaRepository.findById(perfume.getMarcaId()).map(m -> m.getNombre()).orElse(null);
        String categoriaNombre = categoriaRepository.findById(perfume.getCategoriaId()).map(c -> c.getNombre()).orElse(null);
        ImagenResumen imagenPrincipal = perfume.getImagenes() == null ? null : perfume.getImagenes().stream()
                .filter(rel -> cl.agenciaproyecta.api.entity.PerfumeImagen.TIPO_PRINCIPAL.equals(rel.getTipo()))
                .findFirst()
                .map(rel -> new ImagenResumen(rel.getImagen().getId(), rel.getImagen().getRuta(), rel.getImagen().getAlt()))
                .orElse(null);

        String genero = perfume.getEtiquetas().stream().filter(e -> "GENERO".equals(e.getTipo())).map(Etiqueta::getNombre).findFirst().orElse(null);
        String familia = perfume.getEtiquetas().stream().filter(e -> "FAMILIA".equals(e.getTipo())).map(Etiqueta::getNombre).findFirst().orElse(null);
        List<String> descriptores = perfume.getEtiquetas().stream().filter(e -> "DESCRIPTOR".equals(e.getTipo())).map(Etiqueta::getNombre).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<String> notas = perfume.getNotas().stream().map(Nota::getNombre).toList();

        int stockCritico = perfume.getStockCritico() == null ? 3 : perfume.getStockCritico();
        boolean critico = perfume.getStock() != null && perfume.getStock() <= stockCritico;
        BigDecimal precioOferta = perfume.getDescuento() != null && perfume.getDescuento() > 0 ? perfume.getPrecioOferta() : null;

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
                perfume.getPrecio(),
                perfume.getDescuento() == null ? 0 : perfume.getDescuento(),
                precioOferta,
                perfume.getMoneda(),
                perfume.getStock(),
                stockCritico,
                critico,
                perfume.getTemporada(),
                Boolean.TRUE.equals(perfume.getDestacado()),
                Boolean.TRUE.equals(perfume.getNovedad()),
                perfume.getVistas() == null ? 0 : perfume.getVistas(),
                perfume.getActivo(),
                imagenPrincipal
        );
    }

    static BigDecimal calcularPrecioOferta(BigDecimal precio, Integer descuento) {
        if (precio == null || descuento == null || descuento <= 0) return null;
        double factor = 1 - (descuento / 100.0);
        long redondeado = Math.round((precio.doubleValue() * factor) / 1000.0) * 1000 - 10;
        long oferta = Math.max(9990, redondeado);
        return BigDecimal.valueOf(oferta).setScale(2, RoundingMode.HALF_UP);
    }

    private static Integer normalizarDescuento(Integer descuento) {
        if (descuento == null) return 0;
        if (descuento < 0 || descuento > 90) throw new ReglaNegocioException("El descuento debe estar entre 0 y 90");
        return descuento;
    }

    private static String normalizarMoneda(String moneda) {
        if (moneda == null || moneda.isBlank()) return "CLP";
        return moneda.trim().toUpperCase();
    }

    private static String vacioANull(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }
}
