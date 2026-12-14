package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.CotizacionRequest;
import cl.agenciaproyecta.api.dto.CotizacionResponse;
import cl.agenciaproyecta.api.dto.PageResponse;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoEstadoRequest;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.dto.PedidoResponse;
import cl.agenciaproyecta.api.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
@Tag(name = "Pedidos", description = "Checkout, consulta y gestión de pedidos")
public class PedidoController {

    private final PedidoService pedidoService;

    @PostMapping("/cotizar")
    @SecurityRequirements
    @Operation(summary = "Cotizar/validar carrito antes del checkout",
            description = "Valida productos, stock y precios actuales. No crea pedido ni descuenta stock.")
    public CotizacionResponse cotizar(@Valid @RequestBody CotizacionRequest request) {
        return pedidoService.cotizar(request);
    }

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Crear un pedido (la boleta se envía al correo de contacto cuando el pago se aprueba)",
            description = "Checkout para invitados y clientes. El correo de la boleta es el "
                    + "correoContacto del body, no el de la cuenta. No descuenta stock: "
                    + "la regla del proyecto indica descontarlo al aprobar el pago.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido creado; la boleta se envía cuando el pago queda aprobado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos"),
            @ApiResponse(responseCode = "404", description = "Perfume o comuna inexistente"),
            @ApiResponse(responseCode = "409", description = "Perfume no disponible o sin stock")
    })
    public ResponseEntity<PedidoCreadoResponse> crear(
            @Valid @RequestBody PedidoRequest request,
            Authentication autenticacion) {

        PedidoCreadoResponse creado = pedidoService.crear(request, correoOpcional(autenticacion));
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(ubicacion).body(creado);
    }

    @GetMapping
    @Operation(summary = "Listar pedidos (ADMINISTRADOR o VENDEDOR)")
    public PageResponse<PedidoResponse> listar(@ParameterObject Pageable pageable,
                                               @RequestParam(required = false) cl.agenciaproyecta.api.entity.EstadoPedido estado,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(required = false) LocalDate desde,
                                               @RequestParam(required = false) LocalDate hasta) {
        return pedidoService.listar(estado, q, desde, hasta, pageable);
    }

    @GetMapping("/mios")
    @Operation(summary = "Listar mis pedidos (CLIENTE autenticado)")
    public PageResponse<PedidoResponse> mios(Authentication autenticacion, @ParameterObject Pageable pageable) {
        return pedidoService.listarMios(autenticacion.getName(), pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver detalle de un pedido (dueño o personal)")
    public PedidoResponse buscar(@PathVariable Long id, Authentication autenticacion) {
        return pedidoService.buscarPorId(id, autenticacion.getName(), esPersonal(autenticacion));
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado de un pedido (ADMINISTRADOR o VENDEDOR)")
    public PedidoResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody PedidoEstadoRequest request) {
        return pedidoService.cambiarEstado(id, request.estado());
    }

    @PostMapping("/{id}/boleta")
    @Operation(summary = "Reenviar la boleta de un pedido",
            description = "Solo administrador y vendedor. Devuelve 502 si el SMTP falla.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Boleta reenviada"),
            @ApiResponse(responseCode = "404", description = "Pedido inexistente"),
            @ApiResponse(responseCode = "502", description = "El correo no pudo enviarse")
    })
    public BoletaEnviadaResponse reenviarBoleta(@PathVariable Long id) {
        return pedidoService.reenviarBoleta(id);
    }

    private static String correoOpcional(Authentication autenticacion) {
        if (autenticacion == null
                || !autenticacion.isAuthenticated()
                || autenticacion instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return autenticacion.getName();
    }

    private static boolean esPersonal(Authentication autenticacion) {
        if (autenticacion == null) return false;
        for (GrantedAuthority autoridad : autenticacion.getAuthorities()) {
            String rol = autoridad.getAuthority().replaceFirst("^ROLE_", "");
            if ("ADMINISTRADOR".equals(rol) || "VENDEDOR".equals(rol)) {
                return true;
            }
        }
        return false;
    }
}
