package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotNull;

public record MarcarLeidoRequest(
        @NotNull(message = "El campo leido es obligatorio")
        Boolean leido
) {
}
