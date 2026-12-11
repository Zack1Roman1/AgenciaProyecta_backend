package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CotizacionItemRequest(
        @NotNull(message = "El perfume es obligatorio")
        Long perfumeId,
        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        Integer cantidad
) {}
