package cl.agenciaproyecta.api.dto;

/** Cuerpo de la notificación de Mercado Pago: {"type":"payment","data":{"id":"123"}}. */
public record WebhookPagoRequest(String type, String action, Data data) {

    public record Data(String id) {
    }
}
