package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.UsuarioRequest;
import cl.agenciaproyecta.api.dto.UsuarioResponse;
import cl.agenciaproyecta.api.entity.Usuario;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UsuarioMapper {

    @Mapping(source = "rol.nombre", target = "rol")
    @Mapping(source = "comuna.nombre", target = "comuna")
    @Mapping(source = "comuna.region.nombre", target = "region")
    @Mapping(source = "comuna.id", target = "comunaId")
    @Mapping(source = "comuna.region.id", target = "regionId")
    @Mapping(source = "createdAt", target = "creadoEn")
    UsuarioResponse toResponse(Usuario usuario);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "googleId", ignore = true)
    @Mapping(target = "activo", ignore = true)
    @Mapping(target = "rol", ignore = true)
    @Mapping(target = "comuna", ignore = true)
    @Mapping(target = "deletedAt", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    Usuario toEntity(UsuarioRequest request);
}
