package cl.agenciaproyecta.api.service;

/**
 * Sesión de pago creada por la pasarela. {@code url} es la ruta del simulador
 * o el init_point de Mercado Pago; {@code referenciaExterna} solo viene
 * informada en modo simulado (en Mercado Pago llega después, por webhook).
 */
public record SesionPago(String modo, String url, String preferenciaId, String referenciaExterna) {
}
