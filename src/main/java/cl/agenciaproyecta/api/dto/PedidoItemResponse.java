package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

public record PedidoItemResponse(
        Long id,
        Long productoId,
        String codigo,
        String nombre,
        String marca,
        String familia,
        Integer ml,
        BigDecimal precioUnitario,
        Integer cantidad,
        BigDecimal subtotal
) {
}
