package cl.agenciaproyecta.api.exception;

/** Datos de pago que no se pueden procesar (total 0, monto distinto, moneda distinta...). → 422 */
public class PagoInvalidoException extends RuntimeException {
    public PagoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
