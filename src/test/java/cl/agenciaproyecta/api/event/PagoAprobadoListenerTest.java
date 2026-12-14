package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.service.BoletaEmailService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PagoAprobadoListenerTest {

    private final BoletaEmailService correo = mock(BoletaEmailService.class);
    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final PagoAprobadoListener listener = new PagoAprobadoListener(correo, pedidos);

    private static BoletaPedido boleta() {
        return new BoletaPedido(1L, 10001L, cl.agenciaproyecta.api.entity.EstadoPedido.pagada, LocalDateTime.now(), "Ana", "ana@correo.cl", "+56911111111",
                "Calle 1", "Santiago", "RM", List.of(), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN);
    }

    @Test
    void enviaLaBoletaAlAprobarElPago() {
        when(pedidos.reservarEnvioBoleta(eq(1L), any())).thenReturn(1);

        listener.alAprobarPago(new PagoAprobadoEvent(boleta()));

        verify(correo).enviar(any(BoletaPedido.class));
    }

    @Test
    void noRepiteLaBoletaSiYaSeEnvio() {
        when(pedidos.reservarEnvioBoleta(eq(1L), any())).thenReturn(0);

        listener.alAprobarPago(new PagoAprobadoEvent(boleta()));

        verify(correo, never()).enviar(any(BoletaPedido.class));
    }

    @Test
    void unFalloDeCorreoNoSePropagaYLiberaLaReserva() {
        when(pedidos.reservarEnvioBoleta(eq(1L), any())).thenReturn(1);
        doThrow(new CorreoNoEnviadoException("ana@correo.cl", new RuntimeException("smtp")))
                .when(correo).enviar(any(BoletaPedido.class));

        assertThatCode(() -> listener.alAprobarPago(new PagoAprobadoEvent(boleta())))
                .doesNotThrowAnyException();
        verify(pedidos).liberarEnvioBoleta(1L);
    }
}
