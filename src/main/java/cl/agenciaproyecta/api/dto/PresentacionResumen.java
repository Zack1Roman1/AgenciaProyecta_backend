package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

/** Otra presentación (otro ml) del mismo perfume: misma marca y mismo nombre. */
public record PresentacionResumen(
        Long id,
        String slug,
        Integer ml,
        BigDecimal precio,
        BigDecimal precioOferta,
        Integer stock
) {
}
