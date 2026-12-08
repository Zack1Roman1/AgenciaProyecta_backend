package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Solo el id del pedido: el monto y los ítems se leen siempre de la base de datos. */
public record PreferenciaRequest(@NotNull @Positive Long pedidoId) {
}
