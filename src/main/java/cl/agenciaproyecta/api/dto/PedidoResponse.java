package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPedido;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoResponse(
        Long id,
        Long numero,
        Long usuarioId,
        EstadoPedido estado,
        String metodoPago,
        String pagoEstado,
        LocalDateTime creadoEn,
        BigDecimal subtotal,
        BigDecimal descuento,
        BigDecimal envio,
        BigDecimal total,
        ClientePedidoResponse cliente,
        List<PedidoItemResponse> items
) {

    public record ClientePedidoResponse(
            String nombre,
            String correo,
            String telefono,
            String direccion,
            Integer comunaId,
            String comuna,
            Integer regionId,
            String region
    ) {
    }
}
