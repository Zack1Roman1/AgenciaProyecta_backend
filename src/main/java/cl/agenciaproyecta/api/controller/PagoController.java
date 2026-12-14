package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.PagoResponse;
import cl.agenciaproyecta.api.dto.PagosPedidoResponse;
import cl.agenciaproyecta.api.dto.PreferenciaRequest;
import cl.agenciaproyecta.api.dto.PreferenciaResponse;
import cl.agenciaproyecta.api.dto.SimuladoResolverRequest;
import cl.agenciaproyecta.api.dto.SimuladoSesionResponse;
import cl.agenciaproyecta.api.dto.WebhookPagoRequest;
import cl.agenciaproyecta.api.dto.WebhookRespuesta;
import cl.agenciaproyecta.api.service.PagoService;
import cl.agenciaproyecta.api.service.WebhookFirmaValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/pagos")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Pagos", description = "Mercado Pago Checkout Pro, webhook y pasarela simulada")
public class PagoController {

    private final PagoService pagoService;
    private final WebhookFirmaValidator firmaValidator;

    @PostMapping("/mercadopago/preferencia")
    @SecurityRequirements
    @Operation(summary = "Crear el pago de un pedido",
            description = "Recibe solo el pedidoId; el monto sale del pedido. En modo simulado devuelve "
                    + "`url` (/pago/simulado/{token}); en sandbox/producción devuelve `initPoint`.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pago pendiente creado"),
            @ApiResponse(responseCode = "404", description = "Pedido inexistente"),
            @ApiResponse(responseCode = "409", description = "Pedido no pendiente o ya pagado"),
            @ApiResponse(responseCode = "422", description = "Total del pedido inválido"),
            @ApiResponse(responseCode = "502", description = "Mercado Pago no respondió")
    })
    public ResponseEntity<PreferenciaResponse> crearPreferencia(@Valid @RequestBody PreferenciaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pagoService.crearPreferencia(request.pedidoId()));
    }

    @PostMapping("/simulado/{pedidoId}")
    @SecurityRequirements
    @Operation(summary = "Crear una sesión de pago simulada (solo modo simulado)",
            description = "Equivale a la preferencia en modo simulado. 404 si el modo no es simulado.")
    public ResponseEntity<PreferenciaResponse> crearSesionSimulada(@PathVariable Long pedidoId) {
        pagoService.exigirSimulador();
        return ResponseEntity.status(HttpStatus.CREATED).body(pagoService.crearPreferencia(pedidoId));
    }

    @GetMapping("/simulado/{token}")
    @SecurityRequirements
    @Operation(summary = "Datos de la sesión simulada (monto, pedido y estado)")
    public SimuladoSesionResponse sesionSimulada(@PathVariable String token) {
        return pagoService.consultarSesionSimulada(token);
    }

    @PostMapping("/simulado/{token}/resolver")
    @SecurityRequirements
    @Operation(summary = "Aprobar, rechazar o dejar pendiente un pago simulado",
            description = "Un solo uso: tras aprobar o rechazar, repetir devuelve 409. 404 fuera del modo simulado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Pago actualizado"),
            @ApiResponse(responseCode = "404", description = "Token inexistente o modo no simulado"),
            @ApiResponse(responseCode = "409", description = "Sesión ya resuelta")
    })
    public PagoResponse resolverSimulado(@PathVariable String token,
                                         @Valid @RequestBody SimuladoResolverRequest request) {
        return pagoService.resolverSimulado(token, request.resultado());
    }

    @PostMapping("/webhook")
    @SecurityRequirements
    @Operation(summary = "Webhook de Mercado Pago",
            description = "Acepta el webhook actual (data.id en query o body + x-signature) y el formato IPN "
                    + "antiguo (topic=payment&id=...). Si trae x-signature se valida (HMAC-SHA256) y una firma "
                    + "inválida es 401. Sin firma (IPN, simulador) el pago se verifica igual consultando la API de "
                    + "Mercado Pago, que es la única fuente de verdad. Los eventos que no son de pago responden 200 "
                    + "sin hacer nada, y el procesamiento es idempotente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notificación recibida (procesada o ignorada)"),
            @ApiResponse(responseCode = "400", description = "JSON inválido o pago sin id"),
            @ApiResponse(responseCode = "401", description = "Firma presente pero inválida"),
            @ApiResponse(responseCode = "502", description = "No se pudo consultar a Mercado Pago (reintentará)")
    })
    public WebhookRespuesta webhook(
            @RequestHeader(value = "x-signature", required = false) String firma,
            @RequestHeader(value = "x-request-id", required = false) String requestId,
            @RequestParam(value = "data.id", required = false) String dataIdQuery,
            @RequestParam(value = "id", required = false) String idIpn,
            @RequestParam(value = "type", required = false) String tipoQuery,
            @RequestParam(value = "topic", required = false) String topicIpn,
            @RequestBody(required = false) WebhookPagoRequest cuerpo) {

        String tipo = primeroConTexto(tipoQuery, topicIpn,
                cuerpo != null ? cuerpo.type() : null,
                cuerpo != null && cuerpo.action() != null ? cuerpo.action().split("\\.")[0] : null);
        if (!"payment".equals(tipo)) {
            // merchant_order, plan, etc.: Mercado Pago los manda siempre; se confirma con 200 para que no reintente.
            log.debug("Webhook ignorado: tipo '{}' no es de pago", tipo);
            return new WebhookRespuesta(false, "evento ignorado");
        }

        String dataIdFirmado = primeroConTexto(dataIdQuery,
                cuerpo != null && cuerpo.data() != null ? cuerpo.data().id() : null);
        String dataId = primeroConTexto(dataIdFirmado, idIpn);
        if (dataId == null || !dataId.matches("\\d{1,20}")) {
            log.warn("Webhook de pago rechazado: falta el id del pago o no es numérico");
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "data.id inválido");
        }

        if (StringUtils.hasText(firma)) {
            firmaValidator.validar(firma, requestId, dataIdFirmado);
        } else {
            log.info("Webhook de pago {} sin firma (IPN o simulador): se verifica contra la API de Mercado Pago", dataId);
        }
        return pagoService.procesarNotificacionDePago(dataId);
    }

    private static String primeroConTexto(String... valores) {
        for (String valor : valores) {
            if (StringUtils.hasText(valor)) {
                return valor;
            }
        }
        return null;
    }

    @GetMapping("/pedido/{pedidoId}")
    @Operation(summary = "Estado de los pagos de un pedido",
            description = "El cliente solo ve sus propios pedidos; administrador y vendedor ven todos.")
    public PagosPedidoResponse pagosDelPedido(@PathVariable Long pedidoId, Authentication autenticacion) {
        return pagoService.pagosDelPedido(pedidoId, autenticacion.getName(), esPersonal(autenticacion));
    }

    @GetMapping("/mios")
    @Operation(summary = "Pagos de los pedidos del cliente autenticado")
    public List<PagoResponse> mios(Authentication autenticacion) {
        return pagoService.pagosDelUsuario(autenticacion.getName());
    }

    @PostMapping("/{id}/reembolso")
    @Operation(summary = "Reembolsar un pago aprobado (solo administrador)",
            description = "Devuelve el dinero en la pasarela, repone el stock y cancela el pedido.")
    public PagoResponse reembolsar(@PathVariable Long id) {
        return pagoService.reembolsar(id);
    }

    private static boolean esPersonal(Authentication autenticacion) {
        for (GrantedAuthority autoridad : autenticacion.getAuthorities()) {
            String rol = autoridad.getAuthority().replaceFirst("^ROLE_", "");
            if (PagoService.esRolDePersonal(rol)) {
                return true;
            }
        }
        return false;
    }
}
