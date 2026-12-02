package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.BlogGestionResponse;
import cl.agenciaproyecta.api.dto.BlogPublicoResponse;
import cl.agenciaproyecta.api.dto.BlogRequest;
import cl.agenciaproyecta.api.dto.BlogResponse;
import cl.agenciaproyecta.api.dto.BlogResumenResponse;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.ImagenUrl;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Mapper(componentModel = "spring")
public interface BlogMapper {

    @Mapping(source = "usuario.id", target = "autorId")
    @Mapping(source = "usuario.nombre", target = "autorNombre")
    @Mapping(source = "usuario.correo", target = "autorCorreo")
    BlogResponse toResponse(Blog blog);

    BlogPublicoResponse toPublico(Blog blog);

    BlogResumenResponse toResumen(Blog blog);

    @Mapping(source = "usuario.nombre", target = "autorNombre")
    BlogGestionResponse toGestion(Blog blog);

    ImagenResumen toImagenResumen(ImagenUrl imagen);

    default List<ImagenResumen> toImagenes(Set<ImagenUrl> imagenes) {
        if (imagenes == null) {
            return null;
        }
        return imagenes.stream()
                .sorted(Comparator.comparing(ImagenUrl::getId))
                .map(this::toImagenResumen)
                .toList();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "usuario", ignore = true)
    @Mapping(target = "imagenPrincipal", ignore = true)
    @Mapping(target = "imagenes", ignore = true)
    @Mapping(target = "fechaCreacion", ignore = true)
    Blog toEntity(BlogRequest request);
}
