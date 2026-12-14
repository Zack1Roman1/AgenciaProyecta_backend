package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BoletaEmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private BoletaEmailService service;

    @BeforeEach
    void setUp() {
        service = new BoletaEmailService(mailSender);
        ReflectionTestUtils.setField(service, "remitente", "no-responder@agenciaproyecta.cl");
        ReflectionTestUtils.setField(service, "nombreRemitente", "Agencia Proyecta");
        when(mailSender.createMimeMessage())
                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));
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
    void armaYEnviaElMensajeMultipartSinLanzarExcepcion() throws Exception {
        assertThatCode(() -> service.enviar(boleta())).doesNotThrowAnyException();

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        mensaje.saveChanges();

        assertThat(mensaje.getSubject()).contains("#7");
        assertThat(mensaje.getAllRecipients()[0].toString()).isEqualTo("ana@correo.cl");
        assertThat(mensaje.getContentType()).startsWith("multipart/");
    }
}
