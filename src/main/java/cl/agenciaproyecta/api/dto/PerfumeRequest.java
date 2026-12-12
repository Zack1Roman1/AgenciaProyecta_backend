package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.List;

public record PerfumeRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre no puede superar los 255 caracteres")
        String nombre,

        @Size(max = 280, message = "El slug no puede superar los 280 caracteres")
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "El slug solo puede tener minúsculas, números y guiones")
        String slug,

        @NotNull(message = "La marca es obligatoria")
        Long marcaId,

        @NotNull(message = "La categoría es obligatoria")
        Long categoriaId,

        @Size(max = 5000, message = "La descripción no puede superar los 5000 caracteres")
        String descripcion,

        @NotBlank(message = "El género es obligatorio")
        String genero,

        String familia,

        List<String> descriptores,

        List<String> notas,

        @NotNull(message = "Los ml son obligatorios")
        @Min(value = 1, message = "Los ml deben ser mayores a 0")
        Integer ml,

        @NotBlank(message = "El código es obligatorio")
        @Size(max = 60, message = "El código no puede superar los 60 caracteres")
        String codigo,

        @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor a 0")
        BigDecimal precio,

        @Min(value = 0, message = "El descuento no puede ser negativo")
        @Max(value = 90, message = "El descuento no puede superar 90")
        Integer descuento,

        @Size(max = 3, message = "La moneda debe tener 3 caracteres")
        String moneda,

        @NotNull(message = "El stock es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        @Min(value = 0, message = "El stock crítico no puede ser negativo")
        Integer stockCritico,

        @Size(max = 20, message = "La temporada no puede superar los 20 caracteres")
        String temporada,

        Boolean destacado,
        Boolean novedad,
        Boolean activo
) {
}
