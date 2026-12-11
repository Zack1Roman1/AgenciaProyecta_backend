package cl.agenciaproyecta.api.dto;

public record DashboardResumenResponse(
        long totalUsuarios,
        long totalPerfumes,
        long totalPedidos,
        long pedidosPendientes,
        long pedidosPagados,
        long perfumesCriticos
) {}
