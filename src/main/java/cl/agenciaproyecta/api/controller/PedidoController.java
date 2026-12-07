package cl.agenciaproyecta.api.controller;

import cl.agenciaproyecta.api.dto.BoletaEnviadaResponse;
import cl.agenciaproyecta.api.dto.PedidoCreadoResponse;
import cl.agenciaproyecta.api.dto.PedidoRequest;
import cl.agenciaproyecta.api.service.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
@Tag(name = "Pedidos", description = "Checkout y envío de la boleta por correo")
public class PedidoController {

    private final PedidoService pedidoService;

    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Crear un pedido y enviar la boleta al correo de contacto",
            description = "Checkout para invitados y clientes. El correo de la boleta es el "
                    + "correoContacto del body, no el de la cuenta. No descuenta stock: "
                    + "la regla del proyecto indica descontarlo al aprobar el pago.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Pedido creado; la boleta se envía después del commit"),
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
}
