package cl.agenciaproyecta.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Checkout mínimo: datos de contacto y líneas del carrito. La boleta se envía
 * al correo de contacto, que puede ser distinto al de la cuenta autenticada.
 */
public record PedidoRequest(

        @NotEmpty(message = "El pedido debe tener al menos un perfume")
        List<@Valid PedidoItemRequest> items,

        @NotBlank(message = "El nombre de contacto es obligatorio")
        @Size(max = 255, message = "El nombre de contacto no puede superar los 255 caracteres")
        String nombreContacto,

        @NotBlank(message = "El correo de contacto es obligatorio")
        @Email(message = "El correo de contacto no tiene un formato válido")
        @Size(max = 255, message = "El correo de contacto no puede superar los 255 caracteres")
        String correoContacto,

        @NotBlank(message = "El teléfono de contacto es obligatorio")
        @Pattern(regexp = "\\+?[0-9]{8,14}", message = "El teléfono debe tener entre 8 y 14 dígitos, con + opcional")
        String telefonoContacto,

        @NotBlank(message = "La dirección de entrega es obligatoria")
        @Size(max = 255, message = "La dirección no puede superar los 255 caracteres")
        String direccionEntrega,

        @NotNull(message = "La comuna es obligatoria")
        Integer idComuna
) {
}
