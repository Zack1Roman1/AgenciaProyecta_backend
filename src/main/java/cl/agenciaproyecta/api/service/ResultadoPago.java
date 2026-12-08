package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.entity.EstadoPago;

import java.math.BigDecimal;

/**
 * Estado de un pago según la pasarela. {@code monto} puede ser null (simulador):
 * en ese caso no hay monto externo que contrastar con el pedido.
 */
public record ResultadoPago(
        String referenciaExterna,
        EstadoPago estado,
        String estadoExterno,
        BigDecimal monto,
        String pedidoReferencia,
        String resumen) {
}
