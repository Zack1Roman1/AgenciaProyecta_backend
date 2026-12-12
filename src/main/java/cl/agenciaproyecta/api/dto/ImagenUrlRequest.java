package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Registra una imagen que vive en otro sitio: solo se guarda la referencia, no se descarga. */
public record ImagenUrlRequest(

        @NotBlank(message = "La URL es obligatoria")
        @Size(max = 1000, message = "La URL no puede superar los 1000 caracteres")
        String url,

        @Size(max = 255, message = "El texto alternativo no puede superar los 255 caracteres")
        String alt
) {
}
