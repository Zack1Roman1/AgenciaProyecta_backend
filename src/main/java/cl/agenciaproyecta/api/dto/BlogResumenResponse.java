package cl.agenciaproyecta.api.dto;

import java.time.LocalDateTime;

/** Versión liviana para el listado público: sin contenido, galería ni datos del autor. */
public record BlogResumenResponse(
        Long id,
        String titulo,
        String slug,
        String descripcionCorta,
        LocalDateTime publicadoAt,
        ImagenResumen imagenPrincipal
) {
}
