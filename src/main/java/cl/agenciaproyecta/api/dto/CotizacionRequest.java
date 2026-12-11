package cl.agenciaproyecta.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CotizacionRequest(
        @NotEmpty(message = "El carrito no puede estar vacío")
        List<@Valid CotizacionItemRequest> items
) {}
