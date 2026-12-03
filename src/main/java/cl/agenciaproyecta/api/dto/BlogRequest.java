package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para crear o actualizar un blog. El autor se obtiene del token, no del cuerpo.
 * El slug es opcional: si no viene se genera a partir del título.
 * imagenPrincipalId es opcional: si viene, la imagen se usa como portada
 * y también se agrega a la galería.
 */
public record BlogRequest(

        @NotBlank(message = "El título es obligatorio")
        @Size(max = 255, message = "El título no puede superar los 255 caracteres")
        String titulo,

        @Size(max = 300, message = "El slug no puede superar los 300 caracteres")
        @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "El slug solo puede tener minúsculas, números y guiones")
        String slug,

        @Size(max = 500, message = "La descripción corta no puede superar los 500 caracteres")
        String descripcionCorta,

        @NotBlank(message = "El contenido es obligatorio")
        @Size(max = 16000, message = "El contenido no puede superar los 16000 caracteres")
        String contenido,

        Boolean visible,

        Long imagenPrincipalId
) {
}
