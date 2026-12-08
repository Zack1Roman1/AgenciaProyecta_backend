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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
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
            description = "Público pero firmado: valida x-signature (HMAC-SHA256), consulta el pago real y "
                    + "aplica el estado de forma idempotente. Responde 200 aunque no haya cambios.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notificación recibida"),
            @ApiResponse(responseCode = "400", description = "JSON inválido o sin data.id"),
            @ApiResponse(responseCode = "401", description = "Firma inválida"),
            @ApiResponse(responseCode = "502", description = "No se pudo consultar a Mercado Pago (reintentará)")
    })
    public WebhookRespuesta webhook(
            @RequestHeader(value = "x-signature", required = false) String firma,
            @RequestHeader(value = "x-request-id", required = false) String requestId,
            @RequestParam(value = "data.id", required = false) String dataIdQuery,
            @RequestParam(value = "type", required = false) String tipoQuery,
            @RequestBody(required = false) WebhookPagoRequest cuerpo) {

        String dataId = dataIdQuery != null ? dataIdQuery
                : (cuerpo != null && cuerpo.data() != null ? cuerpo.data().id() : null);
        firmaValidator.validar(firma, requestId, dataId);

        String tipo = tipoQuery != null ? tipoQuery : (cuerpo != null ? cuerpo.type() : null);
        if (!"payment".equals(tipo)) {
            return new WebhookRespuesta(false, "evento ignorado");
        }
        if (dataId == null || !dataId.matches("\\d{1,20}")) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "data.id inválido");
        }
        return pagoService.procesarNotificacionDePago(dataId);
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
