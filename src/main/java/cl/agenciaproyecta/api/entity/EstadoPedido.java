package cl.agenciaproyecta.api.entity;

/** Estados permitidos por el CHECK de la tabla pedido. */
public enum EstadoPedido {
    pendiente,
    pagado,
    preparando,
    enviado,
    entregado,
    cancelado
}
