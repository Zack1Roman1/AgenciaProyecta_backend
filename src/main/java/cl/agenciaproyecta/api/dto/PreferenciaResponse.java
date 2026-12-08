package cl.agenciaproyecta.api.dto;

import java.math.BigDecimal;

/**
 * Simulado: viene {@code url}. Sandbox/producción: vienen {@code preferenciaId}
 * e {@code initPoint}. Los campos que no aplican quedan en null.
 */
public record PreferenciaResponse(
        Long pedidoId,
        Long pagoId,
        String modo,
        String url,
        String preferenciaId,
        String initPoint,
        BigDecimal monto) {
}
