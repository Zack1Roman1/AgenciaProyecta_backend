package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.dto.PreferenciaResponse;
import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.dto.WebhookRespuesta;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.MetodoPago;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.event.PagoAprobadoEvent;
import cl.agenciaproyecta.api.exception.PagoInvalidoException;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.repository.PagoRepository;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PagoServiceTest {

    private PagoRepository pagoRepository;
    private PedidoRepository pedidoRepository;
    private PerfumeRepository perfumeRepository;
    private PaymentGateway gateway;
    private PedidoService pedidoService;
    private ApplicationEventPublisher eventos;
    private MercadoPagoProperties props;
    private PagoService servicio;
    private Pedido pedido;

    @BeforeEach
    void preparar() {
        pagoRepository = mock(PagoRepository.class);
        pedidoRepository = mock(PedidoRepository.class);
        perfumeRepository = mock(PerfumeRepository.class);
        gateway = mock(PaymentGateway.class);
        pedidoService = mock(PedidoService.class);
        eventos = mock(ApplicationEventPublisher.class);
        props = new MercadoPagoProperties();
        servicio = construir(gateway);

        pedido = new Pedido();
        pedido.setId(5L);
        pedido.setEstado(EstadoPedido.pendiente);
        pedido.setTotal(new BigDecimal("39980.00"));
        pedido.setCorreoContacto("ana@correo.cl");
        PedidoItem item = new PedidoItem();
        item.setPerfumeId(10L);
        item.setNombre("Perfume");
        item.setCantidad(2);
        item.setPrecioUnitario(new BigDecimal("19990.00"));
        item.setSubtotal(new BigDecimal("39980.00"));
        pedido.agregarItem(item);

        when(pedidoRepository.findById(5L)).thenReturn(Optional.of(pedido));
        when(pedidoRepository.buscarConBloqueo(5L)).thenReturn(Optional.of(pedido));
        when(pagoRepository.save(any(Pago.class))).thenAnswer(inv -> {
            Pago pago = inv.getArgument(0);
            if (pago.getId() == null) {
                pago.setId(99L);
            }
            return pago;
        });
        when(perfumeRepository.descontarStock(anyLong(), anyInt())).thenReturn(1);
    }

    private PagoService construir(PaymentGateway pasarela) {
        return new PagoService(pagoRepository, pedidoRepository, mock(UsuarioRepository.class), pasarela,
                new StockService(perfumeRepository), pedidoService, eventos, props,
                mock(PlatformTransactionManager.class));
    }

    private Pago pagoSimulado(String token) {
        Pago pago = new Pago();
        pago.setId(99L);
        pago.setPedidoId(5L);
        pago.setMetodo(MetodoPago.mercadopago);
        pago.setEstado(EstadoPago.pendiente);
        pago.setMonto(pedido.getTotal());
        pago.setReferenciaExterna(token);
        when(pagoRepository.findByReferenciaExterna(token)).thenReturn(Optional.of(pago));
        when(pagoRepository.buscarPedidoIdPorReferenciaExterna(token)).thenReturn(Optional.of(5L));
        return pago;
    }

    private void usarSimulador() {
        gateway = new SimulatedPaymentGateway();
        servicio = construir(gateway);
    }

    // ---------------------------------------------------------------- preferencia

    @Test
    void laPreferenciaUsaElTotalDelPedidoDeLaBaseDeDatos() {
        usarSimulador();

        PreferenciaResponse respuesta = servicio.crearPreferencia(5L);

        assertThat(respuesta.monto()).isEqualByComparingTo("39980.00");
        assertThat(respuesta.modo()).isEqualTo("simulado");
        assertThat(respuesta.url()).startsWith("/pago/simulado/SIM-");
        assertThat(respuesta.initPoint()).isNull();
        verify(pagoRepository).save(any(Pago.class));
    }

    @Test
    void rechazaUnPedidoQueNoEstaPendiente() {
        pedido.setEstado(EstadoPedido.pagado);
        assertThatThrownBy(() -> servicio.crearPreferencia(5L)).isInstanceOf(ReglaNegocioException.class);
        verify(pagoRepository, never()).save(any());
    }

    @Test
    void rechazaUnTotalEnCero() {
        pedido.setTotal(BigDecimal.ZERO);
        assertThatThrownBy(() -> servicio.crearPreferencia(5L)).isInstanceOf(PagoInvalidoException.class);
    }

    @Test
    void rechazaSiYaHayUnPagoAprobado() {
        when(pagoRepository.existsByPedidoIdAndEstado(5L, EstadoPago.aprobado)).thenReturn(true);
        assertThatThrownBy(() -> servicio.crearPreferencia(5L)).isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    void pedidoInexistenteEs404() {
        when(pedidoRepository.findById(404L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> servicio.crearPreferencia(404L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------------------------------------------------------------- simulador

    @Test
    void aprobarSimuladoDescuentaStockMarcaPagadoYPublicaLaBoletaUnaVez() {
        usarSimulador();
        Pago pago = pagoSimulado("SIM-1");

        servicio.resolverSimulado("SIM-1", ResultadoSimulado.aprobado);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.aprobado);
        assertThat(pago.isStockDescontado()).isTrue();
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.pagado);
        verify(perfumeRepository, times(1)).descontarStock(10L, 2);
        verify(eventos, times(1)).publishEvent(any(PagoAprobadoEvent.class));
    }

    @Test
    void repetirLaResolucionDelMismoTokenEs409YNoDuplicaNada() {
        usarSimulador();
        pagoSimulado("SIM-1");
        servicio.resolverSimulado("SIM-1", ResultadoSimulado.aprobado);

        assertThatThrownBy(() -> servicio.resolverSimulado("SIM-1", ResultadoSimulado.aprobado))
                .isInstanceOf(ReglaNegocioException.class);

        verify(perfumeRepository, times(1)).descontarStock(10L, 2);
        verify(eventos, times(1)).publishEvent(any(PagoAprobadoEvent.class));
    }

    @Test
    void rechazarSimuladoDejaElPedidoPendienteYNoTocaElStock() {
        usarSimulador();
        Pago pago = pagoSimulado("SIM-1");

        servicio.resolverSimulado("SIM-1", ResultadoSimulado.rechazado);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.rechazado);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.pendiente);
        verify(perfumeRepository, never()).descontarStock(anyLong(), anyInt());
        verify(eventos, never()).publishEvent(any());
    }

    @Test
    void pendienteSimuladoNoCambiaNada() {
        usarSimulador();
        Pago pago = pagoSimulado("SIM-1");

        servicio.resolverSimulado("SIM-1", ResultadoSimulado.pendiente);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.pendiente);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.pendiente);
        verify(perfumeRepository, never()).descontarStock(anyLong(), anyInt());
    }

    @Test
    void sinStockAlAprobarElPedidoSeCancelaYElPagoQuedaRechazado() {
        usarSimulador();
        Pago pago = pagoSimulado("SIM-1");
        when(perfumeRepository.descontarStock(10L, 2)).thenReturn(0);

        servicio.resolverSimulado("SIM-1", ResultadoSimulado.aprobado);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.rechazado);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.cancelado);
        assertThat(pago.isStockDescontado()).isFalse();
        verify(eventos, never()).publishEvent(any());
    }

    @Test
    void elSimuladorNoExisteEnSandboxNiProduccion() {
        props.setModo("sandbox");
        PaymentGateway real = mock(PaymentGateway.class);
        PagoService servicioReal = construir(real);

        assertThatThrownBy(() -> servicioReal.resolverSimulado("SIM-1", ResultadoSimulado.aprobado))
                .isInstanceOf(RecursoNoEncontradoException.class);
        assertThatThrownBy(() -> servicioReal.consultarSesionSimulada("SIM-1"))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void unTokenQueNoEsSimuladoEs404() {
        usarSimulador();
        assertThatThrownBy(() -> servicio.resolverSimulado("123456", ResultadoSimulado.aprobado))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    // ---------------------------------------------------------------- webhook

    private ResultadoPago resultadoMp(EstadoPago estado, String monto) {
        return new ResultadoPago("555", estado, "approved", new BigDecimal(monto), "5", "status=approved");
    }

    private Pago pagoPendienteSinReferencia() {
        Pago pago = new Pago();
        pago.setId(99L);
        pago.setPedidoId(5L);
        pago.setMetodo(MetodoPago.mercadopago);
        pago.setEstado(EstadoPago.pendiente);
        pago.setMonto(pedido.getTotal());
        when(pagoRepository.findByReferenciaExterna("555")).thenReturn(Optional.empty());
        when(pagoRepository.findFirstByPedidoIdAndMetodoAndEstadoAndReferenciaExternaIsNullOrderByIdDesc(
                5L, MetodoPago.mercadopago, EstadoPago.pendiente)).thenReturn(Optional.of(pago));
        return pago;
    }

    @Test
    void webhookAprobadoAsignaElPaymentIdYDescuentaStock() {
        Pago pago = pagoPendienteSinReferencia();
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.aprobado, "39980"));

        WebhookRespuesta respuesta = servicio.procesarNotificacionDePago("555");

        assertThat(respuesta.procesado()).isTrue();
        assertThat(pago.getReferenciaExterna()).isEqualTo("555");
        assertThat(pago.getEstado()).isEqualTo(EstadoPago.aprobado);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.pagado);
        verify(perfumeRepository, times(1)).descontarStock(10L, 2);
    }

    @Test
    void dosWebhooksAprobadosNoDescuentanDosVecesNiEnvianDosBoletas() {
        Pago pago = pagoPendienteSinReferencia();
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.aprobado, "39980"));

        servicio.procesarNotificacionDePago("555");
        // El segundo webhook ya encuentra el pago por su payment id.
        when(pagoRepository.findByReferenciaExterna("555")).thenReturn(Optional.of(pago));
        WebhookRespuesta segunda = servicio.procesarNotificacionDePago("555");

        assertThat(segunda.procesado()).isFalse();
        verify(perfumeRepository, times(1)).descontarStock(10L, 2);
        verify(eventos, times(1)).publishEvent(any(PagoAprobadoEvent.class));
    }

    @Test
    void webhookConMontoDistintoSeDescartaSinTocarNada() {
        Pago pago = pagoPendienteSinReferencia();
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.aprobado, "100"));

        WebhookRespuesta respuesta = servicio.procesarNotificacionDePago("555");

        assertThat(respuesta.procesado()).isFalse();
        assertThat(pago.getEstado()).isEqualTo(EstadoPago.pendiente);
        verify(perfumeRepository, never()).descontarStock(anyLong(), anyInt());
    }

    @Test
    void webhookConExternalReferenceInvalidoSeIgnora() {
        when(gateway.consultar("555")).thenReturn(
                new ResultadoPago("555", EstadoPago.aprobado, "approved", BigDecimal.TEN, "abc", ""));

        assertThat(servicio.procesarNotificacionDePago("555").procesado()).isFalse();
        verify(pedidoRepository, never()).buscarConBloqueo(anyLong());
    }

    @Test
    void unPaymentIdNoSeReutilizaParaOtroPedido() {
        Pago ajeno = new Pago();
        ajeno.setPedidoId(77L);
        ajeno.setEstado(EstadoPago.pendiente);
        when(pagoRepository.findByReferenciaExterna("555")).thenReturn(Optional.of(ajeno));
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.aprobado, "39980"));

        assertThat(servicio.procesarNotificacionDePago("555").procesado()).isFalse();
        assertThat(ajeno.getEstado()).isEqualTo(EstadoPago.pendiente);
        verify(perfumeRepository, never()).descontarStock(anyLong(), anyInt());
    }

    @Test
    void webhookPendienteNoCambiaElEstado() {
        Pago pago = pagoPendienteSinReferencia();
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.pendiente, "39980"));

        servicio.procesarNotificacionDePago("555");

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.pendiente);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.pendiente);
    }

    @Test
    void webhookReembolsadoReponeElStockYCancelaElPedido() {
        Pago pago = new Pago();
        pago.setId(99L);
        pago.setPedidoId(5L);
        pago.setEstado(EstadoPago.aprobado);
        pago.setStockDescontado(true);
        pago.setMonto(pedido.getTotal());
        pedido.setEstado(EstadoPedido.pagado);
        when(pagoRepository.findByReferenciaExterna("555")).thenReturn(Optional.of(pago));
        when(gateway.consultar("555")).thenReturn(resultadoMp(EstadoPago.reembolsado, "39980"));

        servicio.procesarNotificacionDePago("555");

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.reembolsado);
        assertThat(pedido.getEstado()).isEqualTo(EstadoPedido.cancelado);
        verify(perfumeRepository).reponerStock(eq(10L), eq(2));
    }
}
