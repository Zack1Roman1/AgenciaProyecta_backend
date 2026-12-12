package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import cl.agenciaproyecta.api.service.BoletaEmailService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PagoAprobadoListenerTest {

    private final BoletaEmailService correo = mock(BoletaEmailService.class);
    private final PagoAprobadoListener listener = new PagoAprobadoListener(correo);

    private static BoletaPedido boleta() {
        return new BoletaPedido(1L, 10001L, cl.agenciaproyecta.api.entity.EstadoPedido.pagada, LocalDateTime.now(), "Ana", "ana@correo.cl", "+56911111111",
                "Calle 1", "Santiago", "RM", List.of(), BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN);
    }

    @Test
    void enviaLaBoletaAlAprobarElPago() {
        listener.alAprobarPago(new PagoAprobadoEvent(boleta()));
        verify(correo).enviar(any(BoletaPedido.class));
    }

    @Test
    void unFalloDeCorreoNoSePropaga() {
        doThrow(new CorreoNoEnviadoException("ana@correo.cl", new RuntimeException("smtp")))
                .when(correo).enviar(any(BoletaPedido.class));

        assertThatCode(() -> listener.alAprobarPago(new PagoAprobadoEvent(boleta())))
                .doesNotThrowAnyException();
    }
}
