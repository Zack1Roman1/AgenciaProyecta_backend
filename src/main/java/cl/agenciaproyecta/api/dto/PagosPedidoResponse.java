package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPedido;

import java.util.List;

public record PagosPedidoResponse(Long pedidoId, EstadoPedido estadoPedido, List<PagoResponse> pagos) {
}
