package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CambiarRolRequest(
        @NotBlank(message = "El rol es obligatorio")
        @Pattern(regexp = "ADMINISTRADOR|VENDEDOR|CLIENTE", message = "El rol debe ser ADMINISTRADOR, VENDEDOR o CLIENTE")
        String rol
) {
}
