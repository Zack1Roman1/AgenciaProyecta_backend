package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

public record PedidoItemResponse(
        Long id,
        Long perfumeId,
        String nombre,
        String codigo,
        Integer ml,
        Integer cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal
) {
}
