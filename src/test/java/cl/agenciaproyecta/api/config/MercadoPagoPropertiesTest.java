package cl.agenciaproyecta.api.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MercadoPagoPropertiesTest {

    @Test
    void porDefectoEsSimuladoYNoExigeCredenciales() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        assertThat(props.esSimulado()).isTrue();
        assertThatCode(props::validar).doesNotThrowAnyException();
    }

    @Test
    void modoDesconocidoFalla() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setModo("otro");
        assertThatThrownBy(props::validar).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MERCADOPAGO_MODO");
    }

    @Test
    void sandboxSinAccessTokenFalla() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setModo("sandbox");
        assertThatThrownBy(props::validar).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MERCADOPAGO_ACCESS_TOKEN");
    }

    @Test
    void sandboxConAccessTokenArranca() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setModo("sandbox");
        props.setAccessToken("TEST-123");
        assertThatCode(props::validar).doesNotThrowAnyException();
    }

    @Test
    void produccionExigeNotificationUrlHttps() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setModo("produccion");
        props.setAccessToken("APP_USR-1");
        props.setWebhookSecret("secreto");
        props.setNotificationUrl("http://sitio.cl/api/v1/pagos/webhook");
        assertThatThrownBy(props::validar).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HTTPS");

        props.setNotificationUrl("https://sitio.cl/api/v1/pagos/webhook");
        assertThatCode(props::validar).doesNotThrowAnyException();
    }

    @Test
    void produccionExigeSecretoDeWebhook() {
        MercadoPagoProperties props = new MercadoPagoProperties();
        props.setModo("produccion");
        props.setAccessToken("APP_USR-1");
        props.setNotificationUrl("https://sitio.cl/api/v1/pagos/webhook");
        assertThatThrownBy(props::validar).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MERCADOPAGO_WEBHOOK_SECRET");
    }
}
