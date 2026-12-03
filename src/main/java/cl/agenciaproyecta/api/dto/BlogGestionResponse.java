package cl.agenciaproyecta.api.dto;

import java.time.LocalDateTime;

/** Fila del listado de gestión: incluye 'visible' para ver también los blogs desactivados. */
public record BlogGestionResponse(
        Long id,
        String titulo,
        String slug,
        Boolean visible,
        LocalDateTime publicadoAt,
        String autorNombre,
        ImagenResumen imagenPrincipal
) {
}
