package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.exception.FirmaWebhookInvalidaException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookFirmaValidatorTest {

    private WebhookFirmaValidator validador;

    @BeforeEach
    void preparar() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setWebhookSecret("secreto-de-prueba");
        validador = new WebhookFirmaValidator(props);
    }

    private String firmar(String dataId, String requestId, String ts) {
        return "ts=" + ts + ",v1=" + validador.hmac("id:" + dataId + ";request-id:" + requestId + ";ts:" + ts + ";");
    }

    @Test
    void aceptaUnaFirmaValida() {
        String firma = firmar("123456", "req-1", "1704908010");
        assertThatCode(() -> validador.validar(firma, "req-1", "123456")).doesNotThrowAnyException();
    }

    @Test
    void rechazaUnaFirmaAlterada() {
        String firma = firmar("123456", "req-1", "1704908010");
        assertThatThrownBy(() -> validador.validar(firma, "req-1", "999999"))
                .isInstanceOf(FirmaWebhookInvalidaException.class);
        assertThatThrownBy(() -> validador.validar(firma.replace("v1=", "v1=0"), "req-1", "123456"))
                .isInstanceOf(FirmaWebhookInvalidaException.class);
    }

    @Test
    void rechazaFirmaAusenteOMalFormada() {
        assertThatThrownBy(() -> validador.validar(null, "req-1", "123456"))
                .isInstanceOf(FirmaWebhookInvalidaException.class);
        assertThatThrownBy(() -> validador.validar("basura", "req-1", "123456"))
                .isInstanceOf(FirmaWebhookInvalidaException.class);
    }

    @Test
    void sinSecretoConfiguradoFallaCerrado() {
        WebhookFirmaValidator sinSecreto = new WebhookFirmaValidator(new MercadoPagoProperties());
        assertThatThrownBy(() -> sinSecreto.validar("ts=1,v1=abc", "r", "1"))
                .isInstanceOf(FirmaWebhookInvalidaException.class);
    }
}
