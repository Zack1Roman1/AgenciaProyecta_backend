package cl.agenciaproyecta.api.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record UsuarioResponse(
        Long id,
        String run,
        String nombre,
        String apellidos,
        String correo,
        LocalDate fechaNacimiento,
        String direccion,
        String telefono,
        Boolean activo,
        String rol,
        String comuna,
        String region,
        Integer comunaId,
        Integer regionId,
        LocalDateTime creadoEn
) {
}
