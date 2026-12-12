package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.DashboardResumenResponse;
import cl.agenciaproyecta.api.dto.PedidoResponse;
import cl.agenciaproyecta.api.dto.TopProductoResponse;
import cl.agenciaproyecta.api.dto.VentaDiaResponse;
import cl.agenciaproyecta.api.dto.VentaFamiliaResponse;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import cl.agenciaproyecta.api.util.Clp;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Métricas del panel (solo ADMINISTRADOR). "Venta" = pagada | preparando | enviada | entregada. */
@Service
@RequiredArgsConstructor
public class DashboardService {

    static final Set<EstadoPedido> VENTA = Set.of(
            EstadoPedido.pagada, EstadoPedido.preparando, EstadoPedido.enviada, EstadoPedido.entregada);
    static final int MAX_DIAS = 366;
    static final int MAX_LIMITE = 50;

    private final UsuarioRepository usuarioRepository;
    private final PerfumeRepository perfumeRepository;
    private final PedidoRepository pedidoRepository;
    private final PedidoService pedidoService;

    @Transactional(readOnly = true)
    public DashboardResumenResponse resumen() {
        LocalDateTime desde = LocalDate.now().minusDays(29).atStartOfDay();
        return new DashboardResumenResponse(
                usuarioRepository.count(),
                perfumeRepository.count(),
                pedidoRepository.count(),
                pedidoRepository.countByEstado(EstadoPedido.pendiente),
                pedidoRepository.countByEstado(EstadoPedido.pagada),
                perfumeRepository.countCriticosActivos(),
                clp(pedidoRepository.sumarVentasDesde(VENTA, desde)),
                pedidoRepository.contarVentasDesde(VENTA, desde),
                usuarioRepository.countByRolNombreAndActivoTrue("CLIENTE"));
    }

    @Transactional(readOnly = true)
    public List<VentaDiaResponse> ventasPorDia(LocalDate desde, LocalDate hasta) {
        Rango r = rango(desde, hasta);
        Map<LocalDate, Long> porDia = new TreeMap<>();
        for (LocalDate d = r.desde; !d.isAfter(r.hasta); d = d.plusDays(1)) {
            porDia.put(d, 0L);
        }
        for (Pedido p : pedidoRepository.ventasEntre(VENTA, r.desde.atStartOfDay(), r.hasta.plusDays(1).atStartOfDay())) {
            porDia.merge(p.getCreatedAt().toLocalDate(), clp(p.getTotal()), Long::sum);
        }
        List<VentaDiaResponse> out = new ArrayList<>();
        porDia.forEach((f, t) -> out.add(new VentaDiaResponse(f, t)));
        return out;
    }

    @Transactional(readOnly = true)
    public List<VentaFamiliaResponse> ventasPorFamilia(LocalDate desde, LocalDate hasta) {
        Rango r = rango(desde, hasta);
        List<Object[]> filas = pedidoRepository.ventasPorFamilia(
                VENTA, r.desde.atStartOfDay(), r.hasta.plusDays(1).atStartOfDay());
        long suma = filas.stream().mapToLong(f -> clp((BigDecimal) f[1])).sum();
        List<VentaFamiliaResponse> out = new ArrayList<>();
        for (Object[] f : filas) {
            long total = clp((BigDecimal) f[1]);
            double pct = suma == 0 ? 0 : Math.round(total * 1000.0 / suma) / 10.0;
            out.add(new VentaFamiliaResponse((String) f[0], total, pct));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<TopProductoResponse> topProductos(LocalDate desde, LocalDate hasta, int limite) {
        Rango r = rango(desde, hasta);
        int n = Math.max(1, Math.min(limite, MAX_LIMITE));
        List<TopProductoResponse> out = new ArrayList<>();
        for (Object[] f : pedidoRepository.topProductos(VENTA, r.desde.atStartOfDay(),
                r.hasta.plusDays(1).atStartOfDay(), PageRequest.of(0, n))) {
            out.add(new TopProductoResponse((Long) f[0], (String) f[1], (String) f[2],
                    ((Number) f[3]).longValue(), clp((BigDecimal) f[4])));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> ultimosPedidos(int limite) {
        int n = Math.max(1, Math.min(limite, MAX_LIMITE));
        return pedidoService.listar(null, null, null, null, PageRequest.of(0, n)).contenido();
    }

    private static long clp(BigDecimal monto) {
        return monto == null ? 0L : Clp.entero(monto).longValue();
    }

    /** Por defecto, los últimos 30 días (incluido hoy). */
    private static Rango rango(LocalDate desde, LocalDate hasta) {
        LocalDate h = hasta != null ? hasta : LocalDate.now();
        LocalDate d = desde != null ? desde : h.minusDays(29);
        if (d.isAfter(h)) {
            throw new ReglaNegocioException("'desde' no puede ser posterior a 'hasta'");
        }
        if (ChronoUnit.DAYS.between(d, h) + 1 > MAX_DIAS) {
            throw new ReglaNegocioException("El rango máximo es de " + MAX_DIAS + " días");
        }
        return new Rango(d, h);
    }

    private record Rango(LocalDate desde, LocalDate hasta) {}
}
