package cl.agenciaproyecta.api.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Blog visible para el público: no expone datos del autor. */
public record BlogPublicoResponse(
        Long id,
        String titulo,
        String slug,
        String descripcionCorta,
        String contenido,
        LocalDateTime publicadoAt,
        ImagenResumen imagenPrincipal,
        List<ImagenResumen> imagenes
) {
}
