package cl.agenciaproyecta.api.dto;

import java.time.LocalDateTime;

public record MensajeContactoResponse(
        Long id,
        String nombre,
        String correo,
        String comentario,
        LocalDateTime createdAt
) {
}
