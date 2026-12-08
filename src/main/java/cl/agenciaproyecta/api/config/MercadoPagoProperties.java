package cl.agenciaproyecta.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.util.Set;

/** Configuración "mercadopago.*". Nunca se loguea ni se expone el access token. */
@ConfigurationProperties("mercadopago")
@Getter
@Setter
public class MercadoPagoProperties {

    public static final String SIMULADO = "simulado";
    public static final String SANDBOX = "sandbox";
    public static final String PRODUCCION = "produccion";
    private static final Set<String> MODOS = Set.of(SIMULADO, SANDBOX, PRODUCCION);

    private String modo = SIMULADO;
    private String accessToken = "";
    private String publicKey = "";
    private String webhookSecret = "";
    private String notificationUrl = "";
    private String backUrlExito = "http://localhost:5173/compra/exito";
    private String backUrlFalla = "http://localhost:5173/compra/falla";
    private String backUrlPendiente = "http://localhost:5173/compra/pendiente";
    private int timeoutMs = 10000;
    private String apiUrl = "https://api.mercadopago.com";

    public boolean esSimulado() {
        return SIMULADO.equals(modo);
    }

    public boolean esProduccion() {
        return PRODUCCION.equals(modo);
    }

    /** Falla el arranque con un mensaje claro si la configuración no es coherente con el modo. */
    public void validar() {
        if (!MODOS.contains(modo)) {
            throw new IllegalStateException(
                    "MERCADOPAGO_MODO debe ser simulado, sandbox o produccion");
        }
        if (esSimulado()) {
            return;
        }
        if (!StringUtils.hasText(accessToken)) {
            throw new IllegalStateException(
                    "MERCADOPAGO_ACCESS_TOKEN es obligatorio cuando MERCADOPAGO_MODO=" + modo);
        }
        if (esProduccion()) {
            if (!StringUtils.hasText(notificationUrl) || !notificationUrl.startsWith("https://")) {
                throw new IllegalStateException(
                        "MERCADOPAGO_NOTIFICATION_URL debe ser HTTPS en modo produccion");
            }
            if (!StringUtils.hasText(webhookSecret)) {
                throw new IllegalStateException(
                        "MERCADOPAGO_WEBHOOK_SECRET es obligatorio en modo produccion");
            }
        }
    }
}
