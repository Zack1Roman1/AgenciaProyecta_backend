package cl.agenciaproyecta.api.entity;

/** Estados permitidos por el CHECK de la tabla pedido (contrato frontend). */
public enum EstadoPedido {
    pendiente,
    pagada,
    preparando,
    enviada,
    entregada,
    cancelada
}
