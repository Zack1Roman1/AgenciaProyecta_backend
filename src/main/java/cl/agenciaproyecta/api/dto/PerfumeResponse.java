package cl.agenciaproyecta.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

public record PerfumeResponse(
        Long id,
        String slug,
        String codigo,
        String nombre,
        String descripcion,
        Long marcaId,
        String marcaNombre,
        Long categoriaId,
        String categoriaNombre,
        String genero,
        String familia,
        List<String> descriptores,
        List<String> notas,
        Integer ml,
        BigDecimal precio,
        Integer descuento,
        BigDecimal precioOferta,
        String moneda,
        Integer stock,
        Integer stockCritico,
        Boolean critico,
        String temporada,
        Boolean destacado,
        Boolean novedad,
        Integer vistas,
        Boolean activo,
        ImagenResumen imagenPrincipal,
        /** Solo en la ficha (por id o slug); en los listados no se envía. */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        List<PresentacionResumen> otrasPresentaciones
) {
}
