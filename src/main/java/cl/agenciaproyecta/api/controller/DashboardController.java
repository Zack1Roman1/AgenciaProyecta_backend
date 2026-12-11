package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.DashboardResumenResponse;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Dashboard", description = "Resumen para panel administrativo")
public class DashboardController {

    private final UsuarioRepository usuarioRepository;
    private final PerfumeRepository perfumeRepository;
    private final PedidoRepository pedidoRepository;

    @GetMapping("/resumen")
    @Operation(summary = "Resumen general (ADMINISTRADOR o VENDEDOR)")
    public DashboardResumenResponse resumen() {
        long totalUsuarios = usuarioRepository.count();
        long totalPerfumes = perfumeRepository.count();
        long totalPedidos = pedidoRepository.count();
        long pendientes = pedidoRepository.countByEstado(EstadoPedido.pendiente);
        long pagados = pedidoRepository.countByEstado(EstadoPedido.pagado);
        long criticos = perfumeRepository.countCriticosActivos();
        return new DashboardResumenResponse(totalUsuarios, totalPerfumes, totalPedidos, pendientes, pagados, criticos);
    }
}
