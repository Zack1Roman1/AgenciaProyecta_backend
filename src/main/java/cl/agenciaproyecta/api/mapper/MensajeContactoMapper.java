package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.MensajeContactoRequest;
import cl.agenciaproyecta.api.dto.MensajeContactoResponse;
import cl.agenciaproyecta.api.entity.MensajeContacto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MensajeContactoMapper {

    MensajeContactoResponse toResponse(MensajeContacto mensaje);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "leido", ignore = true)
    MensajeContacto toEntity(MensajeContactoRequest request);
}
