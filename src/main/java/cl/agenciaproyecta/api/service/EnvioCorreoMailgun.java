package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Envío por la API HTTPS de Mailgun (puerto 443), que funciona en cualquier plan de Railway.
 * Requiere una "sending key" del dominio, no la contraseña SMTP.
 */
@Service
@Slf4j
@ConditionalOnProperty(name = "app.correo.proveedor", havingValue = "mailgun")
public class EnvioCorreoMailgun implements EnvioCorreo {

    private final RestClient cliente;
    private final String apiKey;
    private final String dominio;

    @Autowired
    public EnvioCorreoMailgun(@Value("${app.correo.mailgun.api-key:}") String apiKey,
                              @Value("${app.correo.mailgun.dominio:}") String dominio,
                              @Value("${app.correo.mailgun.url-base:https://api.mailgun.net}") String urlBase) {
        this(construirCliente(urlBase), apiKey, dominio);
    }

    /** Para pruebas: permite inyectar un RestClient apuntando a un servidor simulado. */
    EnvioCorreoMailgun(RestClient cliente, String apiKey, String dominio) {
        this.cliente = cliente;
        this.apiKey = apiKey;
        this.dominio = dominio;
        if (apiKey == null || apiKey.isBlank() || dominio == null || dominio.isBlank()) {
            log.warn("Proveedor de correo mailgun sin MAILGUN_API_KEY o MAILGUN_DOMAIN: los envíos fallarán");
        }
    }

    private static RestClient construirCliente(String urlBase) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(Duration.ofSeconds(15));
        return RestClient.builder().baseUrl(urlBase).requestFactory(fabrica).build();
    }

    @Override
    public void enviar(CorreoSaliente correo) {
        if (apiKey == null || apiKey.isBlank() || dominio == null || dominio.isBlank()) {
            throw new CorreoNoEnviadoException(correo.para(),
                    new IllegalStateException("Falta MAILGUN_API_KEY o MAILGUN_DOMAIN"));
        }
        MultiValueMap<String, String> formulario = new LinkedMultiValueMap<>();
        formulario.add("from", correo.nombreRemitente() + " <" + correo.remitente() + ">");
        formulario.add("to", correo.para());
        formulario.add("subject", correo.asunto());
        formulario.add("text", correo.texto());
        formulario.add("html", correo.html());

        try {
            cliente.post()
                    .uri("/v3/{dominio}/messages", dominio)
                    .headers(h -> h.setBasicAuth("api", apiKey))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulario)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // Mailgun explica el motivo en el cuerpo (p. ej. destinatario no autorizado en el sandbox).
            log.error("Mailgun rechazó el envío a {}: HTTP {} {}", correo.para(),
                    e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new CorreoNoEnviadoException(correo.para(), e);
        } catch (RestClientException e) {
            log.error("No se pudo conectar con Mailgun para enviar a {}", correo.para(), e);
            throw new CorreoNoEnviadoException(correo.para(), e);
        }
    }
}
