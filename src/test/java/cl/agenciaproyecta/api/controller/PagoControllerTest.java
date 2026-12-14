package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.PagoResponse;
import cl.agenciaproyecta.api.dto.PagosPedidoResponse;
import cl.agenciaproyecta.api.dto.PreferenciaResponse;
import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.dto.WebhookRespuesta;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.MetodoPago;
import cl.agenciaproyecta.api.exception.FirmaWebhookInvalidaException;
import cl.agenciaproyecta.api.exception.PagoInvalidoException;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.security.JwtService;
import cl.agenciaproyecta.api.security.SecurityConfig;
import cl.agenciaproyecta.api.service.PagoService;
import cl.agenciaproyecta.api.service.WebhookFirmaValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PagoController.class)
@Import(SecurityConfig.class)
class PagoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PagoService pagoService;

    @MockitoBean
    private WebhookFirmaValidator firmaValidator;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    private static PagoResponse pago() {
        return new PagoResponse(45L, 123L, MetodoPago.mercadopago, EstadoPago.aprobado,
                new BigDecimal("45990.00"), "SIM-1", LocalDateTime.of(2026, 12, 7, 12, 0));
    }

    @Test
    void preferenciaEsPublicaYDevuelve201() throws Exception {
        when(pagoService.crearPreferencia(123L)).thenReturn(new PreferenciaResponse(
                123L, 45L, "simulado", "/pago/simulado/SIM-1", null, null, new BigDecimal("45990.00")));

        mockMvc.perform(post("/api/v1/pagos/mercadopago/preferencia")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pedidoId\":123}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.modo").value("simulado"))
                .andExpect(jsonPath("$.url").value("/pago/simulado/SIM-1"))
                .andExpect(jsonPath("$.monto").value(45990.00));
    }

    @Test
    void preferenciaIgnoraUnMontoEnviadoPorElNavegadorYExigeElPedidoId() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/mercadopago/preferencia")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"monto\":1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void preferenciaConPedidoNoPendienteEs409() throws Exception {
        when(pagoService.crearPreferencia(1L)).thenThrow(new ReglaNegocioException("no pendiente"));

        mockMvc.perform(post("/api/v1/pagos/mercadopago/preferencia")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pedidoId\":1}"))
                .andExpect(status().isConflict());
    }

    @Test
    void preferenciaConTotalInvalidoEs422() throws Exception {
        when(pagoService.crearPreferencia(1L)).thenThrow(new PagoInvalidoException("total"));

        mockMvc.perform(post("/api/v1/pagos/mercadopago/preferencia")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"pedidoId\":1}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void webhookConFirmaInvalidaEs401YNoProcesaNada() throws Exception {
        doThrow(new FirmaWebhookInvalidaException("mala")).when(firmaValidator).validar(any(), any(), eq("555"));

        mockMvc.perform(post("/api/v1/pagos/webhook?data.id=555&type=payment")
                        .header("x-signature", "ts=1,v1=00").header("x-request-id", "r")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"payment\"}"))
                .andExpect(status().isUnauthorized());

        verify(pagoService, never()).procesarNotificacionDePago(any());
    }

    @Test
    void webhookConFirmaValidaProcesaElPagoYResponde200() throws Exception {
        when(pagoService.procesarNotificacionDePago("555")).thenReturn(new WebhookRespuesta(true, "aprobado"));

        mockMvc.perform(post("/api/v1/pagos/webhook?data.id=555&type=payment")
                        .header("x-signature", "ts=1,v1=ok").header("x-request-id", "r")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"payment\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procesado").value(true));
    }

    @Test
    void webhookConJsonInvalidoEs400() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/webhook?data.id=555")
                        .contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void webhookDeOtroTipoDeEventoSeIgnoraConFirmaValida() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/webhook?data.id=555&type=merchant_order")
                        .header("x-signature", "ts=1,v1=ok")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procesado").value(false));

        verify(pagoService, never()).procesarNotificacionDePago(any());
    }

    @Test
    void webhookSinFirmaPeroConPagoSeVerificaContraLaApiYResponde200() throws Exception {
        when(pagoService.procesarNotificacionDePago("777")).thenReturn(new WebhookRespuesta(true, "aprobado"));

        mockMvc.perform(post("/api/v1/pagos/webhook?data.id=777&type=payment")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procesado").value(true));

        verify(firmaValidator, never()).validar(any(), any(), any());
    }

    @Test
    void webhookIpnAntiguoConTopicEIdSeProcesaSinFirma() throws Exception {
        when(pagoService.procesarNotificacionDePago("888")).thenReturn(new WebhookRespuesta(false, "sin cambios"));

        mockMvc.perform(post("/api/v1/pagos/webhook?topic=payment&id=888"))
                .andExpect(status().isOk());

        verify(pagoService).procesarNotificacionDePago("888");
    }

    @Test
    void webhookMerchantOrderSinFirmaNiIdSeIgnoraConLos200() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/webhook?topic=merchant_order&id=99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procesado").value(false));

        verify(pagoService, never()).procesarNotificacionDePago(any());
    }

    @Test
    void webhookDePagoSinIdEs400() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/webhook?type=payment")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void webhookResuelveElTipoDesdeElActionDelCuerpo() throws Exception {
        when(pagoService.procesarNotificacionDePago("42")).thenReturn(new WebhookRespuesta(true, "aprobado"));

        mockMvc.perform(post("/api/v1/pagos/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"payment.updated\",\"data\":{\"id\":42}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.procesado").value(true));
    }

    @Test
    void resolverSimuladoEsPublicoYDevuelveElPago() throws Exception {
        when(pagoService.resolverSimulado("SIM-1", ResultadoSimulado.aprobado)).thenReturn(pago());

        mockMvc.perform(post("/api/v1/pagos/simulado/SIM-1/resolver")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"resultado\":\"aprobado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));
    }

    @Test
    void resolverSimuladoRechazaResultadosFueraDeLosTresPermitidos() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/simulado/SIM-1/resolver")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"resultado\":\"gratis\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resolverSimuladoRepetidoEs409() throws Exception {
        when(pagoService.resolverSimulado("SIM-1", ResultadoSimulado.aprobado))
                .thenThrow(new ReglaNegocioException("ya resuelta"));

        mockMvc.perform(post("/api/v1/pagos/simulado/SIM-1/resolver")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"resultado\":\"aprobado\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void resolverSimuladoFueraDelModoSimuladoEs404() throws Exception {
        when(pagoService.resolverSimulado(any(), any()))
                .thenThrow(new RecursoNoEncontradoException("Simulador de pagos", "no disponible"));

        mockMvc.perform(post("/api/v1/pagos/simulado/SIM-1/resolver")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"resultado\":\"aprobado\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void consultarPagosDeUnPedidoExigeSesion() throws Exception {
        mockMvc.perform(get("/api/v1/pagos/pedido/123")).andExpect(status().isUnauthorized());
    }

    @Test
    void clienteConsultaLosPagosDeSuPedido() throws Exception {
        when(pagoService.pagosDelPedido(123L, "ana@correo.cl", false))
                .thenReturn(new PagosPedidoResponse(123L, EstadoPedido.pagada, List.of(pago())));

        mockMvc.perform(get("/api/v1/pagos/pedido/123").with(user("ana@correo.cl").roles("CLIENTE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estadoPedido").value("pagada"))
                .andExpect(jsonPath("$.pagos[0].referenciaExterna").value("SIM-1"));
    }

    @Test
    void clienteNoVePagosDeUnPedidoAjeno() throws Exception {
        when(pagoService.pagosDelPedido(eq(9L), any(), eq(false)))
                .thenThrow(new org.springframework.security.access.AccessDeniedException("ajeno"));

        mockMvc.perform(get("/api/v1/pagos/pedido/9").with(user("ana@correo.cl").roles("CLIENTE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void misPagosSoloParaClientes() throws Exception {
        mockMvc.perform(get("/api/v1/pagos/mios").with(user("admin@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void vendedorNoPuedeReembolsar() throws Exception {
        mockMvc.perform(post("/api/v1/pagos/45/reembolso").with(user("v@correo.cl").roles("VENDEDOR")))
                .andExpect(status().isForbidden());
        verify(pagoService, never()).reembolsar(any());
    }

    @Test
    void administradorPuedeReembolsar() throws Exception {
        when(pagoService.reembolsar(45L)).thenReturn(pago());

        mockMvc.perform(post("/api/v1/pagos/45/reembolso").with(user("a@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isOk());
    }

    @Test
    void rutasDePagosSinReglaQuedanDenegadas() throws Exception {
        mockMvc.perform(get("/api/v1/pagos/otra-cosa").with(user("a@correo.cl").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }
}
