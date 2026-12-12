package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.CategoriaRequest;
import cl.agenciaproyecta.api.dto.CategoriaResponse;
import cl.agenciaproyecta.api.entity.Categoria;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.CategoriaRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final PerfumeRepository perfumeRepository;

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarPublico() {
        return categoriaRepository.findByActivoTrueOrderByOrdenAscNombreAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listarGestion() {
        return categoriaRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public CategoriaResponse buscar(Long id) {
        return toResponse(obtener(id));
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest request) {
        validarNombre(request.nombre(), null);
        Categoria c = new Categoria();
        c.setNombre(request.nombre().trim());
        c.setSlug(generarSlug(request.slug(), request.nombre(), null));
        c.setDescripcion(normalizarDescripcion(request.descripcion()));
        c.setOrden(request.orden() != null ? request.orden() : 0);
        c.setActivo(request.activa() == null || request.activa());
        return toResponse(categoriaRepository.save(c));
    }

    @Transactional
    public CategoriaResponse actualizar(Long id, CategoriaRequest request) {
        Categoria c = obtener(id);
        validarNombre(request.nombre(), id);
        c.setNombre(request.nombre().trim());
        c.setSlug(generarSlug(request.slug(), request.nombre(), id));
        c.setDescripcion(normalizarDescripcion(request.descripcion()));
        if (request.orden() != null) c.setOrden(request.orden());
        if (request.activa() != null) c.setActivo(request.activa());
        return toResponse(categoriaRepository.save(c));
    }

    @Transactional
    public void eliminar(Long id) {
        Categoria c = obtener(id);
        if (perfumeRepository.existsByCategoriaId(id)) {
            throw new ReglaNegocioException("No se puede eliminar la categoría porque tiene perfumes asociados");
        }
        categoriaRepository.delete(c);
    }

    private Categoria obtener(Long id) {
        return categoriaRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Categoria", id));
    }

    private void validarNombre(String nombre, Long idActual) {
        boolean existe = idActual == null
                ? categoriaRepository.existsByNombreIgnoreCase(nombre.trim())
                : categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre.trim(), idActual);
        if (existe) throw new ReglaNegocioException("El nombre de categoría ya está registrado");
    }

    private String generarSlug(String slugPedido, String nombre, Long idActual) {
        String base = (slugPedido != null && !slugPedido.isBlank()) ? SlugUtil.slugify(slugPedido) : SlugUtil.slugify(nombre);
        if (base.isBlank()) base = "categoria";
        String candidato = base;
        int sufijo = 2;
        while (idActual == null ? categoriaRepository.existsBySlug(candidato) : categoriaRepository.existsBySlugAndIdNot(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private CategoriaResponse toResponse(Categoria c) {
        return new CategoriaResponse(c.getId(), c.getNombre(), c.getSlug(), c.getDescripcion(), c.getActivo());
    }

    private static String normalizarDescripcion(String descripcion) {
        if (descripcion == null) return null;
        String trimmed = descripcion.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
