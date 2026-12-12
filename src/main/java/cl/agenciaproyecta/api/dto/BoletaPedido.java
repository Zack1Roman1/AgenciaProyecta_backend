package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Datos autocontenidos para armar la boleta. Se construye dentro de la
 * transacción y viaja en el evento, para que el envío posterior no dependa de
 * entidades JPA ya cerradas.
 */
public record BoletaPedido(
        Long pedidoId,
        Long numero,
        EstadoPedido estado,
        LocalDateTime fecha,
        String nombreContacto,
        String correoContacto,
        String telefonoContacto,
        String direccionEntrega,
        String comuna,
        String region,
        List<ItemBoleta> items,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal envio,
        BigDecimal total
) {

    public record ItemBoleta(
            String nombre,
            String codigo,
            Integer ml,
            Integer cantidad,
            BigDecimal precioUnitario,
            BigDecimal subtotal
    ) {
    }
}
