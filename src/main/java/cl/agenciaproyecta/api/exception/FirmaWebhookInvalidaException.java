package cl.agenciaproyecta.api.exception;

/** La firma x-signature del webhook falta o no coincide. → 401 */
public class FirmaWebhookInvalidaException extends RuntimeException {
    public FirmaWebhookInvalidaException(String mensaje) {
        super(mensaje);
    }
}
