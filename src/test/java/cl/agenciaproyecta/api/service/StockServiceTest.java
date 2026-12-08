package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.exception.StockInsuficienteException;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockServiceTest {

    private final PerfumeRepository perfumes = mock(PerfumeRepository.class);
    private final StockService stock = new StockService(perfumes);

    private static Pedido pedido() {
        Pedido pedido = new Pedido();
        pedido.setId(1L);
        PedidoItem item = new PedidoItem();
        item.setPerfumeId(10L);
        item.setNombre("Perfume");
        item.setCantidad(2);
        item.setPrecioUnitario(BigDecimal.TEN);
        item.setSubtotal(BigDecimal.TEN);
        pedido.agregarItem(item);
        return pedido;
    }

    @Test
    void descuentaUnaSolaVezPorPago() {
        when(perfumes.descontarStock(10L, 2)).thenReturn(1);
        Pago pago = new Pago();

        assertThat(stock.descontarSiCorresponde(pedido(), pago)).isTrue();
        assertThat(pago.isStockDescontado()).isTrue();
        assertThat(stock.descontarSiCorresponde(pedido(), pago)).isFalse();

        verify(perfumes).descontarStock(10L, 2);
    }

    @Test
    void sinStockLanzaExcepcionYNoMarcaElPago() {
        when(perfumes.descontarStock(10L, 2)).thenReturn(0);
        Pago pago = new Pago();

        assertThatThrownBy(() -> stock.descontarSiCorresponde(pedido(), pago))
                .isInstanceOf(StockInsuficienteException.class);
        assertThat(pago.isStockDescontado()).isFalse();
    }

    @Test
    void reponeSoloSiSeHabiaDescontado() {
        Pago pago = new Pago();
        assertThat(stock.reponerSiCorresponde(pedido(), pago)).isFalse();
        verify(perfumes, never()).reponerStock(10L, 2);

        pago.setStockDescontado(true);
        assertThat(stock.reponerSiCorresponde(pedido(), pago)).isTrue();
        verify(perfumes).reponerStock(10L, 2);
        assertThat(pago.isStockDescontado()).isFalse();
    }
}
