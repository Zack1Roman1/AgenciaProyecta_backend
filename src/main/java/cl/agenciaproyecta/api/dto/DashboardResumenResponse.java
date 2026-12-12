package cl.agenciaproyecta.api.dto;

/** Resumen del panel. Ventas en CLP enteros; "venta" = pedido pagada/preparando/enviada/entregada. */
public record DashboardResumenResponse(
        long totalUsuarios,
        long totalPerfumes,
        long totalPedidos,
        long pedidosPendientes,
        long pedidosPagados,
        long perfumesCriticos,
        long ventasUltimos30Dias,
        long pedidosUltimos30Dias,
        long clientes
) {}
