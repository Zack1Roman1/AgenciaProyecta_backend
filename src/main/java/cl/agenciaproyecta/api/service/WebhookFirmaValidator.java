package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.exception.FirmaWebhookInvalidaException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Valida x-signature de Mercado Pago: HMAC-SHA256 de
 * "id:[data.id];request-id:[x-request-id];ts:[ts];" con el secreto del webhook.
 * Compara en tiempo constante y falla cerrado si no hay secreto configurado.
 */
@Component
@RequiredArgsConstructor
public class WebhookFirmaValidator {

    private final MercadoPagoProperties props;

    public void validar(String xSignature, String xRequestId, String dataId) {
        if (!StringUtils.hasText(props.getWebhookSecret())) {
            throw new FirmaWebhookInvalidaException("Webhook sin secreto configurado");
        }
        if (!StringUtils.hasText(xSignature) || !StringUtils.hasText(dataId)) {
            throw new FirmaWebhookInvalidaException("Falta la firma o el id del pago");
        }

        String ts = null;
        String v1 = null;
        for (String parte : xSignature.split(",")) {
            String[] par = parte.trim().split("=", 2);
            if (par.length != 2) {
                continue;
            }
            if ("ts".equals(par[0].trim())) {
                ts = par[1].trim();
            } else if ("v1".equals(par[0].trim())) {
                v1 = par[1].trim();
            }
        }
        if (!StringUtils.hasText(ts) || !StringUtils.hasText(v1)) {
            throw new FirmaWebhookInvalidaException("Firma mal formada");
        }

        StringBuilder manifiesto = new StringBuilder("id:").append(dataId.toLowerCase(Locale.ROOT)).append(';');
        if (StringUtils.hasText(xRequestId)) {
            manifiesto.append("request-id:").append(xRequestId).append(';');
        }
        manifiesto.append("ts:").append(ts).append(';');

        byte[] esperado = hmac(manifiesto.toString()).getBytes(StandardCharsets.UTF_8);
        byte[] recibido = v1.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(esperado, recibido)) {
            throw new FirmaWebhookInvalidaException("Firma inválida");
        }
    }

    /** Expuesto para las pruebas: calcula la firma válida de un manifiesto. */
    String hmac(String manifiesto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.getWebhookSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo calcular la firma", e);
        }
    }
}
