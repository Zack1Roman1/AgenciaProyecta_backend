package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.exception.PagoInvalidoException;
import cl.agenciaproyecta.api.exception.PasarelaPagoException;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Checkout Pro real (sandbox o producción) sobre la API REST de Mercado Pago. */
@Slf4j
public class MercadoPagoCheckoutProGateway implements PaymentGateway {

    private static final ParameterizedTypeReference<Map<String, Object>> MAPA =
            new ParameterizedTypeReference<>() { };
    private static final String DESCRIPTOR = "AGENCIA PROYECTA";

    private final MercadoPagoProperties props;
    private final RestClient restClient;

    public MercadoPagoCheckoutProGateway(MercadoPagoProperties props, RestClient restClient) {
        this.props = props;
        this.restClient = restClient;
    }

    @Override
    public SesionPago crearSesion(Pedido pedido, Pago pago) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>();
        for (PedidoItem item : pedido.getItems()) {
            Map<String, Object> linea = new LinkedHashMap<>();
            linea.put("id", item.getCodigo());
            linea.put("title", item.getNombre() + " " + item.getMl() + " ml");
            linea.put("quantity", item.getCantidad());
            linea.put("unit_price", item.getPrecioUnitario().setScale(0, RoundingMode.HALF_UP));
            linea.put("currency_id", "CLP");
            items.add(linea);
        }
        if (pedido.getEnvio() != null && pedido.getEnvio().signum() > 0) {
            Map<String, Object> envio = new LinkedHashMap<>();
            envio.put("id", "ENVIO");
            envio.put("title", "Envío");
            envio.put("quantity", 1);
            envio.put("unit_price", pedido.getEnvio().setScale(0, RoundingMode.HALF_UP));
            envio.put("currency_id", "CLP");
            items.add(envio);
        }
        cuerpo.put("items", items);
        cuerpo.put("external_reference", String.valueOf(pedido.getId()));
        cuerpo.put("payer", Map.of("email", pedido.getCorreoContacto()));

        Map<String, Object> backUrls = new LinkedHashMap<>();
        backUrls.put("success", props.getBackUrlExito());
        backUrls.put("failure", props.getBackUrlFalla());
        backUrls.put("pending", props.getBackUrlPendiente());
        cuerpo.put("back_urls", backUrls);
        if (props.getBackUrlExito() != null && props.getBackUrlExito().startsWith("https://")) {
            cuerpo.put("auto_return", "approved");
        }
        if (StringUtils.hasText(props.getNotificationUrl())) {
            cuerpo.put("notification_url", props.getNotificationUrl());
        }
        cuerpo.put("statement_descriptor", DESCRIPTOR);

        Map<String, Object> respuesta;
        try {
            respuesta = restClient.post()
                    .uri("/checkout/preferences")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.getAccessToken())
                    .header("X-Idempotency-Key", "pref-" + pago.getReferencia() + "-" + UUID.randomUUID())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .body(MAPA);
        } catch (RestClientException e) {
            throw new PasarelaPagoException("No se pudo crear la preferencia en Mercado Pago", e);
        }
        if (respuesta == null || respuesta.get("id") == null) {
            throw new PasarelaPagoException("Mercado Pago no devolvió la preferencia", null);
        }

        String preferenciaId = String.valueOf(respuesta.get("id"));
        String initPoint = props.esProduccion()
                ? texto(respuesta.get("init_point"))
                : primeroNoVacio(texto(respuesta.get("sandbox_init_point")), texto(respuesta.get("init_point")));
        if (!StringUtils.hasText(initPoint)) {
            throw new PasarelaPagoException("Mercado Pago no devolvió la URL de pago", null);
        }
        return new SesionPago(props.getModo(), initPoint, preferenciaId, null);
    }

    @Override
    public ResultadoPago consultar(String referenciaExterna) {
        Map<String, Object> pago;
        try {
            pago = restClient.get()
                    .uri("/v1/payments/{id}", referenciaExterna)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.getAccessToken())
                    .retrieve()
                    .body(MAPA);
        } catch (HttpClientErrorException e) {
            HttpStatusCode codigo = e.getStatusCode();
            if (codigo.value() == 404) {
                throw new RecursoNoEncontradoException("Pago en Mercado Pago", referenciaExterna);
            }
            throw new PasarelaPagoException("Mercado Pago rechazó la consulta del pago", e);
        } catch (RestClientException e) {
            throw new PasarelaPagoException("No se pudo consultar el pago en Mercado Pago", e);
        }
        if (pago == null) {
            throw new PasarelaPagoException("Mercado Pago devolvió una respuesta vacía", null);
        }

        String moneda = texto(pago.get("currency_id"));
        if (!"CLP".equals(moneda)) {
            throw new PagoInvalidoException("La moneda del pago debe ser CLP");
        }
        Object montoCrudo = pago.get("transaction_amount");
        if (montoCrudo == null) {
            throw new PagoInvalidoException("El pago no informa monto");
        }
        BigDecimal monto = new BigDecimal(String.valueOf(montoCrudo));
        String status = texto(pago.get("status"));
        String resumen = "status=" + status
                + "; detail=" + texto(pago.get("status_detail"))
                + "; metodo=" + texto(pago.get("payment_method_id"))
                + "; tipo=" + texto(pago.get("payment_type_id"));

        return new ResultadoPago(referenciaExterna, traducirEstado(status), status, monto,
                texto(pago.get("external_reference")), resumen);
    }

    @Override
    public ResultadoPago resolverSimulado(String referenciaExterna, ResultadoSimulado resultado) {
        throw new UnsupportedOperationException("La simulación solo existe en modo simulado");
    }

    @Override
    public void reembolsar(String referenciaExterna) {
        try {
            restClient.post()
                    .uri("/v1/payments/{id}/refunds", referenciaExterna)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.getAccessToken())
                    .header("X-Idempotency-Key", "refund-" + referenciaExterna)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new PasarelaPagoException("Mercado Pago no pudo reembolsar el pago", e);
        }
    }

    @Override
    public boolean soportaSimulacion() {
        return false;
    }

    static EstadoPago traducirEstado(String status) {
        if (status == null) {
            return EstadoPago.pendiente;
        }
        return switch (status) {
            case "approved" -> EstadoPago.aprobado;
            case "rejected", "cancelled" -> EstadoPago.rechazado;
            case "refunded", "charged_back" -> EstadoPago.reembolsado;
            default -> EstadoPago.pendiente; // pending, in_process, in_mediation, authorized
        };
    }

    private static String texto(Object valor) {
        return valor == null ? null : String.valueOf(valor);
    }

    private static String primeroNoVacio(String a, String b) {
        return StringUtils.hasText(a) ? a : b;
    }
}
