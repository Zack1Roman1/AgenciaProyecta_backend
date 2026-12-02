package cl.agenciaproyecta.api.dto;

/** Dueño de una imagen. Hoy el único tipo es BLOG. */
public record DuenoResponse(
        String tipo,
        Long id
) {
}
