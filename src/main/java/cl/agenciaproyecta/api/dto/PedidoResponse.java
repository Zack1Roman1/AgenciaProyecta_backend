package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponse(
        Long id,
        Long usuarioId,
        EstadoPedido estado,
        String nombreContacto,
        String correoContacto,
        String telefonoContacto,
        String direccionEntrega,
        Integer comunaId,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal total,
        LocalDateTime createdAt,
        List<PedidoItemResponse> items
) {
}
