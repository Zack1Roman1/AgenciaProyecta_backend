package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.MetodoPago;
import cl.agenciaproyecta.api.entity.Pago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PagoResponse(
        Long id,
        Long pedidoId,
        MetodoPago metodo,
        EstadoPago estado,
        BigDecimal monto,
        String referenciaExterna,
        LocalDateTime creadoEn) {

    public static PagoResponse de(Pago pago) {
        return new PagoResponse(pago.getId(), pago.getPedidoId(), pago.getMetodo(), pago.getEstado(),
                pago.getMonto(), pago.getReferenciaExterna(), pago.getCreatedAt());
    }
}
