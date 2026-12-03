package cl.agenciaproyecta.api.dto;

import java.util.List;

/** Ficha completa de una imagen y todos los dueños que la usan. */
public record ImagenResponse(
        Long id,
        String ruta,
        String alt,
        List<DuenoResponse> duenos
) {
}
