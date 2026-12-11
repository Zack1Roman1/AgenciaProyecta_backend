package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.MarcaRequest;
import cl.agenciaproyecta.api.dto.MarcaResponse;
import cl.agenciaproyecta.api.entity.Marca;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.MarcaRepository;
import cl.agenciaproyecta.api.util.SlugUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MarcaService {

    private final MarcaRepository marcaRepository;

    @Transactional(readOnly = true)
    public List<MarcaResponse> listarPublico() {
        return marcaRepository.findByActivoTrueOrderByNombreAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<MarcaResponse> listarGestion() {
        return marcaRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public MarcaResponse buscar(Long id) {
        return toResponse(obtener(id));
    }

    @Transactional
    public MarcaResponse crear(MarcaRequest request) {
        validarNombre(request.nombre(), null);
        Marca marca = new Marca();
        marca.setNombre(request.nombre().trim());
        marca.setSlug(generarSlug(request.slug(), request.nombre(), null));
        marca.setActivo(request.activo() == null || request.activo());
        return toResponse(marcaRepository.save(marca));
    }

    @Transactional
    public MarcaResponse actualizar(Long id, MarcaRequest request) {
        Marca marca = obtener(id);
        validarNombre(request.nombre(), id);
        marca.setNombre(request.nombre().trim());
        marca.setSlug(generarSlug(request.slug(), request.nombre(), id));
        if (request.activo() != null) marca.setActivo(request.activo());
        return toResponse(marcaRepository.save(marca));
    }

    @Transactional
    public void eliminar(Long id) {
        Marca marca = obtener(id);
        marcaRepository.delete(marca);
    }

    private Marca obtener(Long id) {
        return marcaRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Marca", id));
    }

    private void validarNombre(String nombre, Long idActual) {
        boolean existe = idActual == null
                ? marcaRepository.existsByNombreIgnoreCase(nombre.trim())
                : marcaRepository.existsByNombreIgnoreCaseAndIdNot(nombre.trim(), idActual);
        if (existe) throw new ReglaNegocioException("El nombre de marca ya está registrado");
    }

    private String generarSlug(String slugPedido, String nombre, Long idActual) {
        String base = (slugPedido != null && !slugPedido.isBlank()) ? SlugUtil.slugify(slugPedido) : SlugUtil.slugify(nombre);
        if (base.isBlank()) base = "marca";
        String candidato = base;
        int sufijo = 2;
        while (idActual == null ? marcaRepository.existsBySlug(candidato) : marcaRepository.existsBySlugAndIdNot(candidato, idActual)) {
            candidato = base + "-" + sufijo++;
        }
        return candidato;
    }

    private MarcaResponse toResponse(Marca m) {
        return new MarcaResponse(m.getId(), m.getNombre(), m.getSlug(), m.getActivo());
    }
}
