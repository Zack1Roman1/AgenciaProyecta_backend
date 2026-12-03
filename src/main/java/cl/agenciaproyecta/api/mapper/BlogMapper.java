package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.BlogGestionResponse;
import cl.agenciaproyecta.api.dto.BlogPublicoResponse;
import cl.agenciaproyecta.api.dto.BlogRequest;
import cl.agenciaproyecta.api.dto.BlogResponse;
import cl.agenciaproyecta.api.dto.BlogResumenResponse;
import cl.agenciaproyecta.api.dto.ImagenResumen;
import cl.agenciaproyecta.api.entity.Blog;
import cl.agenciaproyecta.api.entity.BlogImagen;
import cl.agenciaproyecta.api.entity.Imagen;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface BlogMapper {

    @Mapping(source = "usuario.id", target = "autorId")
    @Mapping(source = "usuario.nombre", target = "autorNombre")
    @Mapping(source = "usuario.correo", target = "autorCorreo")
    @Mapping(target = "imagenPrincipal", expression = "java(toImagenPrincipal(blog))")
    @Mapping(target = "imagenes", expression = "java(toImagenes(blog))")
    BlogResponse toResponse(Blog blog);

    @Mapping(target = "imagenPrincipal", expression = "java(toImagenPrincipal(blog))")
    @Mapping(target = "imagenes", expression = "java(toImagenes(blog))")
    BlogPublicoResponse toPublico(Blog blog);

    @Mapping(target = "imagenPrincipal", expression = "java(toImagenPrincipal(blog))")
    BlogResumenResponse toResumen(Blog blog);

    @Mapping(source = "usuario.nombre", target = "autorNombre")
    @Mapping(target = "imagenPrincipal", expression = "java(toImagenPrincipal(blog))")
    BlogGestionResponse toGestion(Blog blog);

    ImagenResumen toImagenResumen(Imagen imagen);

    default ImagenResumen toImagenPrincipal(Blog blog) {
        if (blog == null || blog.getImagenes() == null) {
            return null;
        }
        return blog.getImagenes().stream()
                .filter(relacion -> BlogImagen.TIPO_PRINCIPAL.equals(relacion.getTipo()))
                .findFirst()
                .map(BlogImagen::getImagen)
                .map(this::toImagenResumen)
                .orElse(null);
    }

    default List<ImagenResumen> toImagenes(Blog blog) {
        if (blog == null || blog.getImagenes() == null) {
            return List.of();
        }
        return blog.getImagenes().stream()
                .map(BlogImagen::getImagen)
                .map(this::toImagenResumen)
                .toList();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "usuario", ignore = true)
    @Mapping(target = "imagenes", ignore = true)
    @Mapping(target = "publicadoAt", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    Blog toEntity(BlogRequest request);
}
