package cl.agenciaproyecta.api.mapper;

import cl.agenciaproyecta.api.dto.ContactoRequest;
import cl.agenciaproyecta.api.dto.ContactoResponse;
import cl.agenciaproyecta.api.entity.Contacto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ContactoMapper {

    ContactoResponse toResponse(Contacto contacto);

    @Mapping(target = "id", ignore = true)
    Contacto toEntity(ContactoRequest request);
}
