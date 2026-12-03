package cl.agenciaproyecta.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public record BlogResponse(
        Long id,
        String titulo,
        String slug,
        String descripcionCorta,
        String contenido,
        Boolean visible,
        LocalDateTime publicadoAt,
        Long autorId,
        String autorNombre,
        String autorCorreo,
        ImagenResumen imagenPrincipal,
        List<ImagenResumen> imagenes
) {
}
