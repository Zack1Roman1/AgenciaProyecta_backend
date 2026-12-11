package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PerfumeRequest;
import cl.agenciaproyecta.api.dto.PerfumeResponse;
import cl.agenciaproyecta.api.entity.Perfume;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.mapper.PerfumeMapper;
import cl.agenciaproyecta.api.repository.CategoriaRepository;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class PerfumeService {

    private final PerfumeRepository perfumeRepository;
    private final PerfumeMapper perfumeMapper;
    private final MarcaRepository marcaRepository;
    private final CategoriaRepository categoriaRepository;

    @Transactional
    public PerfumeResponse crear(PerfumeRequest request) {
        validarCodigoUnico(request.codigo(), null);
        Perfume perfume = perfumeMapper.toEntity(request);
        perfume.setSlug(generarSlug(request.slug(), request.nombre(), null));
        perfume.setCodigo(request.codigo().trim());
        if (request.moneda() == null || request.moneda().isBlank()) {
            perfume.setMoneda("CLP");
        } else {
            perfume.setMoneda(request.moneda().trim().toUpperCase());
        }
        if (request.activo() == null) {
            perfume.setActivo(true);
        }
        if (request.stockCritico() == null) {
            perfume.setStockCritico(0);
        }
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} creado ({})", guardado.getId(), guardado.getCodigo());
        return toResponseEnriquecido(guardado);
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarPublico(String q, Long categoriaId, Long marcaId,
                                                       java.math.BigDecimal minPrecio,
                                                       java.math.BigDecimal maxPrecio,
                                                       Pageable pageable) {
        return PageResponse.de(perfumeRepository.buscar(vacioANull(q), categoriaId, marcaId, minPrecio, maxPrecio, true, false, pageable)
                .map(this::toResponseEnriquecido));
    }

    @Transactional(readOnly = true)
    public PageResponse<PerfumeResponse> listarGestion(String q, Long categoriaId, Long marcaId,
                                                       java.math.BigDecimal minPrecio,
                                                       java.math.BigDecimal maxPrecio,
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
        return enriquecer(perfumeMapper.toResponse(perfume), perfume);
    }

    @Transactional(readOnly = true)
    public PerfumeResponse buscarGestion(Long id) {
        Perfume perfume = buscar(id);
        return enriquecer(perfumeMapper.toResponse(perfume), perfume);
    }

    @Transactional
    public PerfumeResponse actualizar(Long id, PerfumeRequest request) {
        Perfume perfume = buscar(id);
        validarCodigoUnico(request.codigo(), id);
        perfumeMapper.actualizar(request, perfume);
        perfume.setSlug(generarSlug(request.slug(), request.nombre(), id));
        perfume.setCodigo(request.codigo().trim());
        if (request.moneda() != null && !request.moneda().isBlank()) {
            perfume.setMoneda(request.moneda().trim().toUpperCase());
        }
        if (request.activo() != null) {
            perfume.setActivo(request.activo());
        }
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} actualizado", id);
        return toResponseEnriquecido(guardado);
    }

    @Transactional
    public PerfumeResponse cambiarEstado(Long id, boolean activo) {
        Perfume perfume = buscar(id);
        perfume.setActivo(activo);
        if (activo) {
            perfume.setDeletedAt(null);
        }
        Perfume guardado = perfumeRepository.save(perfume);
        log.info("Perfume {} {}", id, activo ? "activado" : "desactivado");
        return toResponseEnriquecido(guardado);
    }

    @Transactional
    public void eliminar(Long id) {
        Perfume perfume = buscar(id);
        // Borrado lógico para no romper pedidos históricos (pedido_item conserva snapshot).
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
        if (existe) {
            throw new ReglaNegocioException("El código de perfume ya está registrado");
        }
    }

    private String generarSlug(String slugPedido, String nombre, Long idActual) {
        String base = slugPedido != null && !slugPedido.isBlank()
                ? SlugUtil.slugify(slugPedido)
                : SlugUtil.slugify(nombre);
        if (base.isBlank()) {
            base = "perfume";
        }
        String candidato = base;
        int sufijo = 2;
        while (idActual == null
                ? perfumeRepository.existsBySlug(candidato)
                : perfumeRepository.existsBySlugAndIdNot(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private PerfumeResponse toResponseEnriquecido(Perfume perfume) {
        return enriquecer(perfumeMapper.toResponse(perfume), perfume);
    }

    private PerfumeResponse enriquecer(PerfumeResponse base, Perfume perfume) {
        String marcaNombre = marcaRepository.findById(perfume.getMarcaId()).map(m -> m.getNombre()).orElse(null);
        String categoriaNombre = categoriaRepository.findById(perfume.getCategoriaId()).map(c -> c.getNombre()).orElse(null);
        ImagenResumen imagenPrincipal = perfume.getImagenes() == null ? null : perfume.getImagenes().stream()
                .filter(rel -> cl.agenciaproyecta.api.entity.PerfumeImagen.TIPO_PRINCIPAL.equals(rel.getTipo()))
                .findFirst()
                .map(rel -> new ImagenResumen(rel.getImagen().getId(), rel.getImagen().getRuta(), rel.getImagen().getAlt()))
                .orElse(null);
        return new PerfumeResponse(base.id(), base.nombre(), base.slug(), base.marcaId(), marcaNombre,
                base.categoriaId(), categoriaNombre, base.descripcion(), base.ml(), base.codigo(), base.precio(),
                base.moneda(), base.stock(), base.stockCritico(), base.temporada(), base.activo(), imagenPrincipal);
    }

    private static String vacioANull(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }
}
