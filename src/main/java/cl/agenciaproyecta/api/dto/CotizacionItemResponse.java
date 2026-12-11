package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

public record CotizacionItemResponse(
        Long perfumeId,
        String nombre,
        String codigo,
        Integer ml,
        BigDecimal precioUnitario,
        Integer cantidad,
        BigDecimal subtotal,
        Integer stockDisponible,
        boolean disponible,
        String mensaje
) {}
