package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.dto.BoletaPedido;

/** Se publica dentro de la transacción del checkout y se procesa después del commit. */
public record PedidoCreadoEvent(BoletaPedido boleta) {
}
