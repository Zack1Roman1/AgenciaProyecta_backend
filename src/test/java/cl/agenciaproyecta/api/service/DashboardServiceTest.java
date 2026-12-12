package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.VentaDiaResponse;
import cl.agenciaproyecta.api.dto.VentaFamiliaResponse;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PerfumeRepository perfumeRepository;
    @Mock
    private PedidoRepository pedidoRepository;
    @Mock
    private PedidoService pedidoService;
    @InjectMocks
    private DashboardService service;

    private static Pedido pedido(LocalDateTime fecha, String total) {
        Pedido p = new Pedido();
        p.setCreatedAt(fecha);
        p.setTotal(new BigDecimal(total));
        return p;
    }

    @Test
    void ventasPorDiaRellenaDiasSinVentasConCero() {
        LocalDate d1 = LocalDate.of(2026, 11, 1);
        when(pedidoRepository.ventasEntre(any(), any(), any())).thenReturn(List.of(
                pedido(d1.atTime(10, 0), "10000"), pedido(d1.atTime(15, 0), "5000"),
                pedido(d1.plusDays(2).atTime(9, 0), "7000")));

        List<VentaDiaResponse> r = service.ventasPorDia(d1, d1.plusDays(3));

        assertEquals(4, r.size());
        assertEquals(15000, r.get(0).total());
        assertEquals(0, r.get(1).total());
        assertEquals(7000, r.get(2).total());
        assertEquals(0, r.get(3).total());
    }

    @Test
    void rangoInvalidoOMuyLargoSeRechaza() {
        LocalDate h = LocalDate.of(2026, 11, 30);
        assertThrows(ReglaNegocioException.class, () -> service.ventasPorDia(h.plusDays(1), h));
        assertThrows(ReglaNegocioException.class, () -> service.ventasPorDia(h.minusDays(366), h));
    }

    @Test
    void ventasPorFamiliaCalculaPorcentajes() {
        when(pedidoRepository.ventasPorFamilia(any(), any(), any())).thenReturn(List.of(
                new Object[]{"FLORAL", new BigDecimal("75000.00")},
                new Object[]{"CÍTRICO", new BigDecimal("25000.00")}));

        List<VentaFamiliaResponse> r = service.ventasPorFamilia(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        assertEquals(75.0, r.get(0).porcentaje());
        assertEquals(25.0, r.get(1).porcentaje());
        assertEquals(75000, r.get(0).total());
    }
}
