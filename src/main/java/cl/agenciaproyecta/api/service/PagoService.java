package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.MercadoPagoProperties;
import cl.agenciaproyecta.api.dto.PagoResponse;
import cl.agenciaproyecta.api.dto.PagosPedidoResponse;
import cl.agenciaproyecta.api.dto.PreferenciaResponse;
import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.dto.SimuladoSesionResponse;
import cl.agenciaproyecta.api.dto.WebhookRespuesta;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.EstadoPedido;
import cl.agenciaproyecta.api.entity.MetodoPago;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.Usuario;
import cl.agenciaproyecta.api.event.PagoAprobadoEvent;
import cl.agenciaproyecta.api.exception.PagoInvalidoException;
import cl.agenciaproyecta.api.exception.RecursoNoEncontradoException;
import cl.agenciaproyecta.api.exception.ReglaNegocioException;
import cl.agenciaproyecta.api.exception.StockInsuficienteException;
import cl.agenciaproyecta.api.repository.PagoRepository;
import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.repository.UsuarioRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Orquesta el pago: preferencia, webhook, simulador y reembolso.
 * Toda aprobación (real o simulada) pasa por {@link #aprobarEnTransaccion}: una sola lógica.
 */
@Service
@Slf4j
public class PagoService {

    private static final String ROL_ADMINISTRADOR = "ADMINISTRADOR";
    private static final String ROL_VENDEDOR = "VENDEDOR";

    private final PagoRepository pagoRepository;
    private final PedidoRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PaymentGateway gateway;
    private final StockService stockService;
    private final PedidoService pedidoService;
    private final ApplicationEventPublisher eventPublisher;
    private final MercadoPagoProperties props;
    private final TransactionTemplate tx;

    public PagoService(PagoRepository pagoRepository,
                       PedidoRepository pedidoRepository,
                       UsuarioRepository usuarioRepository,
                       PaymentGateway gateway,
                       StockService stockService,
                       PedidoService pedidoService,
                       ApplicationEventPublisher eventPublisher,
                       MercadoPagoProperties props,
                       PlatformTransactionManager transactionManager) {
        this.pagoRepository = pagoRepository;
        this.pedidoRepository = pedidoRepository;
        this.usuarioRepository = usuarioRepository;
        this.gateway = gateway;
        this.stockService = stockService;
        this.pedidoService = pedidoService;
        this.eventPublisher = eventPublisher;
        this.props = props;
        this.tx = new TransactionTemplate(transactionManager);
    }

    // ------------------------------------------------------------------ preferencia

    /** Crea un intento de pago con el total que el pedido tiene en la base de datos. */
    @Transactional
    public PreferenciaResponse crearPreferencia(Long pedidoId) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", pedidoId));
        if (pedido.getEstado() != EstadoPedido.pendiente) {
            throw new ReglaNegocioException("El pedido " + pedidoId + " no está pendiente de pago");
        }
        if (pedido.getTotal() == null || pedido.getTotal().signum() <= 0) {
            throw new PagoInvalidoException("El total del pedido debe ser mayor que cero");
        }
        if (pagoRepository.existsByPedidoIdAndEstado(pedidoId, EstadoPago.aprobado)) {
            throw new ReglaNegocioException("El pedido " + pedidoId + " ya tiene un pago aprobado");
        }

        Pago pago = new Pago();
        pago.setPedidoId(pedido.getId());
        pago.setMetodo(MetodoPago.mercadopago);
        pago.setEstado(EstadoPago.pendiente);
        pago.setMonto(pedido.getTotal());
        pago.setReferencia("MP-" + UUID.randomUUID());

        SesionPago sesion = gateway.crearSesion(pedido, pago);
        pago.setPreferenciaId(sesion.preferenciaId());
        pago.setReferenciaExterna(sesion.referenciaExterna());
        Pago guardado = pagoRepository.save(pago);

        boolean simulado = props.esSimulado();
        return new PreferenciaResponse(
                pedido.getId(),
                guardado.getId(),
                sesion.modo(),
                simulado ? sesion.url() : null,
                sesion.preferenciaId(),
                simulado ? null : sesion.url(),
                guardado.getMonto());
    }

    // ------------------------------------------------------------------ simulador

    @Transactional(readOnly = true)
    public SimuladoSesionResponse consultarSesionSimulada(String token) {
        exigirSimulador();
        Pago pago = pagoRepository.findByReferenciaExterna(token)
                .filter(p -> token.startsWith(SimulatedPaymentGateway.PREFIJO))
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión de pago", token));
        return new SimuladoSesionResponse(token, pago.getPedidoId(), pago.getMonto(), pago.getEstado());
    }

    public PagoResponse resolverSimulado(String token, ResultadoSimulado resultado) {
        exigirSimulador();
        if (!token.startsWith(SimulatedPaymentGateway.PREFIJO)) {
            throw new RecursoNoEncontradoException("Sesión de pago", token);
        }
        Long pedidoId = pagoRepository.buscarPedidoIdPorReferenciaExterna(token)
                .orElseThrow(() -> new RecursoNoEncontradoException("Sesión de pago", token));
        ResultadoPago resultadoPago = gateway.resolverSimulado(token, resultado);
        return aplicarConFallbackDeStock(pedidoId, resultadoPago, true).pago();
    }

    // ------------------------------------------------------------------ webhook

    /** Consulta el pago real y aplica su estado. Idempotente. Los casos ignorados devuelven 200. */
    public WebhookRespuesta procesarNotificacionDePago(String paymentId) {
        ResultadoPago resultado;
        try {
            resultado = gateway.consultar(paymentId);
        } catch (RecursoNoEncontradoException e) {
            log.warn("Webhook: el pago {} no existe en la pasarela; se ignora", paymentId);
            return new WebhookRespuesta(false, "pago desconocido en la pasarela");
        } catch (PagoInvalidoException e) {
            log.warn("Webhook: pago {} descartado: {}", paymentId, e.getMessage());
            return new WebhookRespuesta(false, e.getMessage());
        }

        Long pedidoId = parsearPedidoId(resultado.pedidoReferencia());
        if (pedidoId == null) {
            log.warn("Webhook: el pago {} no trae un external_reference válido; se ignora", paymentId);
            return new WebhookRespuesta(false, "external_reference inválido");
        }
        try {
            ResultadoAplicacion aplicado = aplicarConFallbackDeStock(pedidoId, resultado, false);
            return new WebhookRespuesta(aplicado.cambio(), aplicado.detalle());
        } catch (RecursoNoEncontradoException | PagoInvalidoException | ReglaNegocioException e) {
            log.warn("Webhook: pago {} del pedido {} descartado: {}", paymentId, pedidoId, e.getMessage());
            return new WebhookRespuesta(false, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ consultas

    @Transactional(readOnly = true)
    public PagosPedidoResponse pagosDelPedido(Long pedidoId, String correo, boolean esPersonal) {
        Pedido pedido = pedidoRepository.findById(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", pedidoId));
        if (!esPersonal) {
            Usuario usuario = usuarioRepository.findByCorreo(correo).orElse(null);
            if (usuario == null || pedido.getUsuarioId() == null
                    || !pedido.getUsuarioId().equals(usuario.getId())) {
                throw new AccessDeniedException("El pedido no pertenece al usuario");
            }
        }
        List<PagoResponse> pagos = pagoRepository.findByPedidoIdOrderByCreatedAtDescIdDesc(pedidoId)
                .stream().map(PagoResponse::de).toList();
        return new PagosPedidoResponse(pedido.getId(), pedido.getEstado(), pagos);
    }

    @Transactional(readOnly = true)
    public List<PagoResponse> pagosDelUsuario(String correo) {
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", correo));
        return pagoRepository.findDelUsuario(usuario.getId()).stream().map(PagoResponse::de).toList();
    }

    public static boolean esRolDePersonal(String rol) {
        return ROL_ADMINISTRADOR.equals(rol) || ROL_VENDEDOR.equals(rol);
    }

    // ------------------------------------------------------------------ reembolso

    /** Devuelve el dinero de un pago aprobado, repone el stock y cancela el pedido. */
    public PagoResponse reembolsar(Long pagoId) {
        Pago previo = pagoRepository.findById(pagoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago", pagoId));
        if (previo.getEstado() != EstadoPago.aprobado) {
            throw new ReglaNegocioException("Solo se puede reembolsar un pago aprobado");
        }
        String referencia = previo.getReferenciaExterna();
        if (!StringUtils.hasText(referencia)) {
            throw new ReglaNegocioException("El pago no tiene referencia en la pasarela");
        }
        gateway.reembolsar(referencia);

        return tx.execute(estado -> {
            Pedido pedido = pedidoRepository.buscarConBloqueo(previo.getPedidoId())
                    .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", previo.getPedidoId()));
            Pago pago = pagoRepository.findById(pagoId).orElseThrow();
            if (pago.getEstado() == EstadoPago.aprobado) {
                marcarReembolsado(pedido, pago);
            }
            return PagoResponse.de(pago);
        });
    }

    // ------------------------------------------------------------------ núcleo

    private ResultadoAplicacion aplicarConFallbackDeStock(Long pedidoId, ResultadoPago resultado,
                                                          boolean simulado) {
        try {
            return tx.execute(estado -> aplicarEnTransaccion(pedidoId, resultado, simulado));
        } catch (StockInsuficienteException e) {
            // La transacción de aprobación se revirtió. Se cancela el pedido en otra.
            log.error("Pago {} aprobado sin stock suficiente (pedido {}): se cancela el pedido. "
                            + "Si el pago fue real, REEMBOLSAR MANUALMENTE.",
                    resultado.referenciaExterna(), pedidoId);
            return tx.execute(estado -> cancelarPorFaltaDeStock(pedidoId, resultado));
        }
    }

    private ResultadoAplicacion aplicarEnTransaccion(Long pedidoId, ResultadoPago r, boolean simulado) {
        Pedido pedido = pedidoRepository.buscarConBloqueo(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", pedidoId));
        Pago pago = resolverPago(pedido, r, simulado);

        if (r.monto() != null && r.monto().compareTo(pedido.getTotal()) != 0) {
            throw new PagoInvalidoException("El monto pagado no coincide con el total del pedido");
        }

        EstadoPago anterior = pago.getEstado();
        pago.setEstadoExterno(r.estadoExterno());
        pago.setPayloadResumen(recortar(r.resumen(), 500));
        pago.setActualizadoAt(LocalDateTime.now());

        switch (r.estado()) {
            case aprobado -> {
                if (anterior == EstadoPago.aprobado || anterior == EstadoPago.reembolsado) {
                    return new ResultadoAplicacion(PagoResponse.de(pago), false, "sin cambios");
                }
                if (pedido.getEstado() != EstadoPedido.pendiente) {
                    log.warn("Pago {} aprobado para el pedido {} que está {}; se ignora",
                            r.referenciaExterna(), pedidoId, pedido.getEstado());
                    return new ResultadoAplicacion(PagoResponse.de(pago), false, "pedido no pendiente");
                }
                aprobarEnTransaccion(pedido, pago);
                return new ResultadoAplicacion(PagoResponse.de(pago), true, "aprobado");
            }
            case rechazado -> {
                if (anterior != EstadoPago.pendiente) {
                    return new ResultadoAplicacion(PagoResponse.de(pago), false, "sin cambios");
                }
                pago.setEstado(EstadoPago.rechazado);
                pagoRepository.save(pago);
                return new ResultadoAplicacion(PagoResponse.de(pago), true, "rechazado");
            }
            case reembolsado -> {
                if (anterior != EstadoPago.aprobado) {
                    return new ResultadoAplicacion(PagoResponse.de(pago), false, "sin cambios");
                }
                marcarReembolsado(pedido, pago);
                return new ResultadoAplicacion(PagoResponse.de(pago), true, "reembolsado");
            }
            default -> {
                pagoRepository.save(pago);
                return new ResultadoAplicacion(PagoResponse.de(pago), false, "pendiente");
            }
        }
    }

    /** Única lógica de aprobación: estado del pago y del pedido, stock y boleta (tras el commit). */
    private void aprobarEnTransaccion(Pedido pedido, Pago pago) {
        stockService.descontarSiCorresponde(pedido, pago);
        pago.setEstado(EstadoPago.aprobado);
        pedido.setEstado(EstadoPedido.pagado);
        pagoRepository.save(pago);
        pedidoRepository.save(pedido);
        eventPublisher.publishEvent(new PagoAprobadoEvent(pedidoService.armarBoleta(pedido)));
    }

    private void marcarReembolsado(Pedido pedido, Pago pago) {
        stockService.reponerSiCorresponde(pedido, pago);
        pago.setEstado(EstadoPago.reembolsado);
        pago.setActualizadoAt(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.cancelado);
        pagoRepository.save(pago);
        pedidoRepository.save(pedido);
    }

    private ResultadoAplicacion cancelarPorFaltaDeStock(Long pedidoId, ResultadoPago r) {
        Pedido pedido = pedidoRepository.buscarConBloqueo(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido", pedidoId));
        Pago pago = resolverPago(pedido, r, r.referenciaExterna() != null
                && r.referenciaExterna().startsWith(SimulatedPaymentGateway.PREFIJO));
        pago.setEstado(EstadoPago.rechazado);
        pago.setEstadoExterno(r.estadoExterno());
        pago.setPayloadResumen(recortar("sin stock al aprobar; " + r.resumen(), 500));
        pago.setActualizadoAt(LocalDateTime.now());
        pedido.setEstado(EstadoPedido.cancelado);
        pagoRepository.save(pago);
        pedidoRepository.save(pedido);
        return new ResultadoAplicacion(PagoResponse.de(pago), true, "cancelado por falta de stock");
    }

    /**
     * Ubica el intento de pago. Simulado: el token ya identifica el pago y debe estar
     * pendiente (un solo uso). Real: por payment id; si es la primera notificación, se
     * asigna al último intento pendiente del pedido. Un payment id nunca cambia de pedido.
     */
    private Pago resolverPago(Pedido pedido, ResultadoPago r, boolean simulado) {
        String referencia = r.referenciaExterna();
        if (simulado) {
            Pago pago = pagoRepository.findByReferenciaExterna(referencia)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Sesión de pago", referencia));
            if (pago.getEstado() != EstadoPago.pendiente) {
                throw new ReglaNegocioException("La sesión de pago simulada ya fue resuelta");
            }
            return pago;
        }
        Pago existente = pagoRepository.findByReferenciaExterna(referencia).orElse(null);
        if (existente != null) {
            if (!existente.getPedidoId().equals(pedido.getId())) {
                throw new PagoInvalidoException("El pago ya está asociado a otro pedido");
            }
            return existente;
        }
        Pago pendiente = pagoRepository
                .findFirstByPedidoIdAndMetodoAndEstadoAndReferenciaExternaIsNullOrderByIdDesc(
                        pedido.getId(), MetodoPago.mercadopago, EstadoPago.pendiente)
                .orElseThrow(() -> new PagoInvalidoException(
                        "El pedido no tiene un intento de pago pendiente para este pago"));
        pendiente.setReferenciaExterna(referencia);
        return pendiente;
    }

    /** 404 si la pasarela activa no es el simulador. */
    public void exigirSimulador() {
        if (!props.esSimulado() || !gateway.soportaSimulacion()) {
            throw new RecursoNoEncontradoException("Simulador de pagos", "no disponible");
        }
    }

    private static Long parsearPedidoId(String referencia) {
        if (referencia == null || !referencia.matches("\\d{1,18}")) {
            return null;
        }
        return Long.valueOf(referencia);
    }

    private static String recortar(String texto, int max) {
        if (texto == null) {
            return null;
        }
        return texto.length() <= max ? texto : texto.substring(0, max);
    }

    private record ResultadoAplicacion(PagoResponse pago, boolean cambio, String detalle) {
    }
}
