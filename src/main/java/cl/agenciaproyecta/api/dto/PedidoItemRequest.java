package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Una línea del checkout: qué perfume y cuántas unidades. */
public record PedidoItemRequest(

        @NotNull(message = "El perfume es obligatorio")
        Long perfumeId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad mínima es 1")
        Integer cantidad
) {
}
