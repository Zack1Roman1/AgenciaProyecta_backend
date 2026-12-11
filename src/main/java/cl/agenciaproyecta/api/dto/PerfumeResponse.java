package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

public record PerfumeResponse(
        Long id,
        String nombre,
        String slug,
        Long marcaId,
        String marcaNombre,
        Long categoriaId,
        String categoriaNombre,
        String descripcion,
        Integer ml,
        String codigo,
        BigDecimal precio,
        String moneda,
        Integer stock,
        Integer stockCritico,
        String temporada,
        Boolean activo,
        ImagenResumen imagenPrincipal
) {
}
