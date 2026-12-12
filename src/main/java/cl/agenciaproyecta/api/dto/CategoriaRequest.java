package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;

public record CategoriaRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 150, message = "El nombre no puede superar los 150 caracteres")
        String nombre,
        @Size(max = 180, message = "El slug no puede superar los 180 caracteres")
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$", message = "El slug solo puede tener minúsculas, números y guiones")
        String slug,
        @Size(max = 255, message = "La descripción no puede superar los 255 caracteres")
        String descripcion,
        @Min(value = 0, message = "El orden no puede ser negativo")
        Integer orden,
        Boolean activa
) {}
