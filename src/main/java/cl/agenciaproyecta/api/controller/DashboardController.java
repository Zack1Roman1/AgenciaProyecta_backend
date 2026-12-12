package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.DashboardResumenResponse;
import cl.agenciaproyecta.api.dto.PedidoResponse;
import cl.agenciaproyecta.api.dto.TopProductoResponse;
import cl.agenciaproyecta.api.dto.VentaDiaResponse;
import cl.agenciaproyecta.api.dto.VentaFamiliaResponse;
import cl.agenciaproyecta.api.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Métricas del panel administrativo (solo ADMINISTRADOR). "
        + "Venta = pedido en estado pagada, preparando, enviada o entregada. Montos en CLP enteros.")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/resumen")
    @Operation(summary = "Contadores generales y ventas de los últimos 30 días")
    public DashboardResumenResponse resumen() {
        return dashboardService.resumen();
    }

    @GetMapping("/ventas-por-dia")
    @Operation(summary = "Ventas por día con días en cero rellenados (máx. 366 días; por defecto últimos 30)")
    public List<VentaDiaResponse> ventasPorDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return dashboardService.ventasPorDia(desde, hasta);
    }

    @GetMapping("/ventas-por-familia")
    @Operation(summary = "Ventas por familia olfativa (según snapshot del ítem) con porcentaje")
    public List<VentaFamiliaResponse> ventasPorFamilia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        return dashboardService.ventasPorFamilia(desde, hasta);
    }

    @GetMapping("/top-productos")
    @Operation(summary = "Productos más vendidos por unidades")
    public List<TopProductoResponse> topProductos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "5") int limite) {
        return dashboardService.topProductos(desde, hasta, limite);
    }

    @GetMapping("/ultimos-pedidos")
    @Operation(summary = "Últimos pedidos (por defecto 6)")
    public List<PedidoResponse> ultimosPedidos(@RequestParam(defaultValue = "6") int limite) {
        return dashboardService.ultimosPedidos(limite);
    }
}
