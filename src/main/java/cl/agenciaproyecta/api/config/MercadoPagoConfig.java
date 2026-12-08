package cl.agenciaproyecta.api.config;

import cl.agenciaproyecta.api.service.MercadoPagoCheckoutProGateway;
import cl.agenciaproyecta.api.service.PaymentGateway;
import cl.agenciaproyecta.api.service.SimulatedPaymentGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/** Elige la pasarela según mercadopago.modo y valida las credenciales al arrancar. */
@Configuration
@EnableConfigurationProperties(MercadoPagoProperties.class)
@Slf4j
public class MercadoPagoConfig {

    @Bean
    public PaymentGateway paymentGateway(MercadoPagoProperties props) {
        props.validar();
        if (props.esSimulado()) {
            log.warn("Mercado Pago en modo SIMULADO: los pagos no son reales");
            return new SimulatedPaymentGateway();
        }
        Duration timeout = Duration.ofMillis(props.getTimeoutMs());
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(timeout).build());
        fabrica.setReadTimeout(timeout);
        RestClient cliente = RestClient.builder()
                .baseUrl(props.getApiUrl())
                .requestFactory(fabrica)
                .build();
        log.info("Mercado Pago en modo {}", props.getModo());
        return new MercadoPagoCheckoutProGateway(props, cliente);
    }
}
