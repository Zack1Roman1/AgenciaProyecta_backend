package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.exception.PagoInvalidoException;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MercadoPagoCheckoutProGatewayTest {

    private static final String BASE = "https://api.mercadopago.com";

    private MercadoPagoProperties props;
    private MockRestServiceServer servidor;
    private MercadoPagoCheckoutProGateway gateway;

    @BeforeEach
    void preparar() {
        props = new MercadoPagoProperties();
        props.setModo("sandbox");
        props.setAccessToken("TEST-token");
        props.setNotificationUrl("https://sitio.cl/api/v1/pagos/webhook");
        props.setBackUrlExito("https://sitio.cl/compra/exito");
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        servidor = MockRestServiceServer.bindTo(builder).build();
        gateway = new MercadoPagoCheckoutProGateway(props, builder.build());
    }

    private static Pedido pedido() {
        Pedido pedido = new Pedido();
        pedido.setId(7L);
        pedido.setCorreoContacto("ana@correo.cl");
        PedidoItem item = new PedidoItem();
        item.setPerfumeId(1L);
        item.setCodigo("SKU-1");
        item.setNombre("Perfume Uno");
        item.setMl(100);
        item.setCantidad(2);
        item.setPrecioUnitario(new BigDecimal("19990.00"));
        item.setSubtotal(new BigDecimal("39980.00"));
        pedido.agregarItem(item);
        pedido.setTotal(new BigDecimal("39980.00"));
        return pedido;
    }

    @Test
    void creaLaPreferenciaConLosDatosDelPedidoYDevuelveSandboxInitPoint() {
        servidor.expect(requestTo(BASE + "/checkout/preferences"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer TEST-token"))
                .andExpect(jsonPath("$.external_reference").value("7"))
                .andExpect(jsonPath("$.items[0].unit_price").value(19990))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].currency_id").value("CLP"))
                .andExpect(jsonPath("$.auto_return").value("approved"))
                .andExpect(jsonPath("$.statement_descriptor").value("AGENCIA PROYECTA"))
                .andRespond(withSuccess(
                        "{\"id\":\"pref-1\",\"init_point\":\"https://mp/prod\",\"sandbox_init_point\":\"https://mp/sandbox\"}",
                        MediaType.APPLICATION_JSON));

        SesionPago sesion = gateway.crearSesion(pedido(), new Pago());

        assertThat(sesion.preferenciaId()).isEqualTo("pref-1");
        assertThat(sesion.url()).isEqualTo("https://mp/sandbox");
        assertThat(sesion.referenciaExterna()).isNull();
        servidor.verify();
    }

    @Test
    void consultaElPagoYTraduceElEstado() {
        servidor.expect(requestTo(BASE + "/v1/payments/555"))
                .andExpect(header("Authorization", "Bearer TEST-token"))
                .andRespond(withSuccess(
                        "{\"status\":\"approved\",\"status_detail\":\"accredited\",\"transaction_amount\":39980,"
                                + "\"currency_id\":\"CLP\",\"external_reference\":\"7\"}",
                        MediaType.APPLICATION_JSON));

        ResultadoPago resultado = gateway.consultar("555");

        assertThat(resultado.estado()).isEqualTo(EstadoPago.aprobado);
        assertThat(resultado.pedidoReferencia()).isEqualTo("7");
        assertThat(resultado.monto()).isEqualByComparingTo("39980");
    }

    @Test
    void rechazaPagosQueNoSonEnPesosChilenos() {
        servidor.expect(requestTo(BASE + "/v1/payments/555"))
                .andRespond(withSuccess(
                        "{\"status\":\"approved\",\"transaction_amount\":10,\"currency_id\":\"USD\","
                                + "\"external_reference\":\"7\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.consultar("555")).isInstanceOf(PagoInvalidoException.class);
    }

    @Test
    void unPagoInexistenteSeReportaComoNoEncontrado() {
        servidor.expect(requestTo(BASE + "/v1/payments/123456")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> gateway.consultar("123456")).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void traduceTodosLosEstadosDeMercadoPago() {
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("approved")).isEqualTo(EstadoPago.aprobado);
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("rejected")).isEqualTo(EstadoPago.rechazado);
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("cancelled")).isEqualTo(EstadoPago.rechazado);
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("in_process")).isEqualTo(EstadoPago.pendiente);
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("pending")).isEqualTo(EstadoPago.pendiente);
        assertThat(MercadoPagoCheckoutProGateway.traducirEstado("refunded")).isEqualTo(EstadoPago.reembolsado);
    }
}
