package cl.agenciaproyecta.api.dto;

/** Datos mínimos de una imagen para incrustar en respuestas de blog. */
public record ImagenResumen(
        Long id,
        String url
) {
}
