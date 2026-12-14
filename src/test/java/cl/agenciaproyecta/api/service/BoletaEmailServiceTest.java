package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BoletaEmailServiceTest {

    private final EnvioCorreo envioCorreo = mock(EnvioCorreo.class);
    private BoletaEmailService service;

    @BeforeEach
    void setUp() {
        service = new BoletaEmailService(envioCorreo);
        ReflectionTestUtils.setField(service, "remitente", "no-responder@agenciaproyecta.cl");
        ReflectionTestUtils.setField(service, "nombreRemitente", "Agencia Proyecta");
    }

    private static BoletaPedido boleta() {
        BoletaPedido.ItemBoleta item = new BoletaPedido.ItemBoleta(
                "212 SEXY", "PERF-002", 100, 2, new BigDecimal("24990"), new BigDecimal("49980"));
        return new BoletaPedido(7L, 10007L, EstadoPedido.pagada, LocalDateTime.now(), "Ana Pérez",
                "ana@correo.cl", "+56911111111", "Calle 1 <b>", "Santiago", "Metropolitana",
                List.of(item), new BigDecimal("49980"), BigDecimal.ZERO, new BigDecimal("4990"),
                new BigDecimal("54970"));
    }

    @Test
    void armaElCorreoYLoEntregaAlProveedor() {
        service.enviar(boleta());

        ArgumentCaptor<CorreoSaliente> captor = ArgumentCaptor.forClass(CorreoSaliente.class);
        verify(envioCorreo).enviar(captor.capture());
        CorreoSaliente correo = captor.getValue();

        assertThat(correo.asunto()).contains("#7");
        assertThat(correo.para()).isEqualTo("ana@correo.cl");
        assertThat(correo.remitente()).isEqualTo("no-responder@agenciaproyecta.cl");
        assertThat(correo.nombreRemitente()).isEqualTo("Agencia Proyecta");
        assertThat(correo.texto()).contains("212 SEXY");
        // El HTML escapa los datos del cliente.
        assertThat(correo.html()).contains("Calle 1 &lt;b&gt;").doesNotContain("Calle 1 <b>");
    }
}
