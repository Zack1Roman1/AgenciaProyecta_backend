package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.entity.EstadoPago;

import java.math.BigDecimal;

/** Lo que muestra la pantalla /pago/simulado/:token. */
public record SimuladoSesionResponse(String token, Long pedidoId, BigDecimal monto, EstadoPago estado) {
}
