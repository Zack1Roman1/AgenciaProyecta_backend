package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;
import java.util.List;

public record CotizacionResponse(
        List<CotizacionItemResponse> items,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal envio,
        BigDecimal total,
        boolean valida
) {}
