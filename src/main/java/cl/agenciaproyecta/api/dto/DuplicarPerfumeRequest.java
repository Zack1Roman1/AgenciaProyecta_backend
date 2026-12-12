package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Crea otra presentación de un perfume: misma ficha, otro tamaño, precio y stock propios. */
public record DuplicarPerfumeRequest(

        @NotNull(message = "Los ml son obligatorios")
        @Min(value = 1, message = "Los ml deben ser mayores a 0")
        Integer ml,

        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor a 0")
        BigDecimal precio,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock
) {
}
