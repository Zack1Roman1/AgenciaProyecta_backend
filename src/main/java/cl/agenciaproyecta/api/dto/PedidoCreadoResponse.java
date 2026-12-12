package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Respuesta del checkout. La boleta se envía por correo después del commit. */
public record PedidoCreadoResponse(
        Long id,
        Long numero,
        EstadoPedido estado,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal envio,
        BigDecimal total,
        String correoContacto,
        LocalDateTime creadoEn
) {
}
