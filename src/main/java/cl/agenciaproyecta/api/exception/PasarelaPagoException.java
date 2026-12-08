package cl.agenciaproyecta.api.exception;

/** La pasarela no respondió o respondió con error. → 502 (Mercado Pago reintenta el webhook). */
public class PasarelaPagoException extends RuntimeException {
    public PasarelaPagoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
