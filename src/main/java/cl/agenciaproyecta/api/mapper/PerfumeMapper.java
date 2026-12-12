package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.PerfumeRequest;
import cl.agenciaproyecta.api.dto.PerfumeResponse;
import cl.agenciaproyecta.api.entity.Perfume;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface PerfumeMapper {

    @Mapping(target = "marcaNombre", ignore = true)
    @Mapping(target = "categoriaNombre", ignore = true)
    @Mapping(target = "genero", ignore = true)
    @Mapping(target = "familia", ignore = true)
    @Mapping(target = "descriptores", ignore = true)
    @Mapping(target = "notas", ignore = true)
    @Mapping(target = "critico", ignore = true)
    @Mapping(target = "imagenPrincipal", ignore = true)
    PerfumeResponse toResponse(Perfume perfume);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "imagenes", ignore = true)
    @Mapping(target = "etiquetas", ignore = true)
    @Mapping(target = "notas", ignore = true)
    @Mapping(target = "precioOferta", ignore = true)
    @Mapping(target = "vistas", ignore = true)
    Perfume toEntity(PerfumeRequest request);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "version", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "imagenes", ignore = true)
    @Mapping(target = "etiquetas", ignore = true)
    @Mapping(target = "notas", ignore = true)
    @Mapping(target = "precioOferta", ignore = true)
    @Mapping(target = "vistas", ignore = true)
    void actualizar(PerfumeRequest request, @MappingTarget Perfume perfume);
}
