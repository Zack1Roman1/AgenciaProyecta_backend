package cl.agenciaproyecta.api.dto;

import java.time.LocalDate;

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
        String region
) {
}
