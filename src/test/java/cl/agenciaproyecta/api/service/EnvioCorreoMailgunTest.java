package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EnvioCorreoMailgunTest {

    private static final String BASE = "https://api.mailgun.net";
    private static final String DOMINIO = "sandbox123.mailgun.org";

    private MockRestServiceServer servidor;
    private RestClient cliente;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        servidor = MockRestServiceServer.bindTo(builder).build();
        cliente = builder.build();
    }

    private static CorreoSaliente correo() {
        return new CorreoSaliente("postmaster@sandbox123.mailgun.org", "Agencia Proyecta",
                "ana@correo.cl", "Boleta del pedido #7", "texto", "<p>html</p>");
    }

    @Test
    void enviaElFormularioConAutenticacionBasicaApi() {
        String basic = Base64.getEncoder().encodeToString("api:clave-secreta".getBytes(StandardCharsets.UTF_8));
        servidor.expect(requestTo(BASE + "/v3/" + DOMINIO + "/messages"))
                .andExpect(method(POST))
                .andExpect(header("Authorization", "Basic " + basic))
                .andExpect(content().formDataContains(Map.of(
                        "from", "Agencia Proyecta <postmaster@sandbox123.mailgun.org>",
                        "to", "ana@correo.cl",
                        "subject", "Boleta del pedido #7",
                        "text", "texto",
                        "html", "<p>html</p>")))
                .andRespond(withSuccess("{\"id\":\"<x>\"}", MediaType.APPLICATION_JSON));

        assertThatCode(() -> new EnvioCorreoMailgun(cliente, "clave-secreta", DOMINIO).enviar(correo()))
                .doesNotThrowAnyException();
        servidor.verify();
    }

    @Test
    void unRechazoDeMailgunSeConvierteEnCorreoNoEnviado() {
        servidor.expect(requestTo(BASE + "/v3/" + DOMINIO + "/messages"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).body("Sandbox subdomains are for test purposes only"));

        assertThatThrownBy(() -> new EnvioCorreoMailgun(cliente, "clave-secreta", DOMINIO).enviar(correo()))
                .isInstanceOf(CorreoNoEnviadoException.class);
    }

    @Test
    void sinApiKeyFallaSinLlamarAMailgun() {
        assertThatThrownBy(() -> new EnvioCorreoMailgun(cliente, "", DOMINIO).enviar(correo()))
                .isInstanceOf(CorreoNoEnviadoException.class);
        servidor.verify();
    }
}
