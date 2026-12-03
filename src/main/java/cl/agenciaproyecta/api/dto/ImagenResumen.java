package cl.agenciaproyecta.api.dto;

/** Datos mínimos de una imagen para incrustar en respuestas de blog o perfume. */
public record ImagenResumen(
        Long id,
        String ruta,
        String alt
) {
}
