package cl.agenciaproyecta.api.exception;

/** El stock no alcanza al aprobar el pago. Revierte la transacción de aprobación. */
public class StockInsuficienteException extends ReglaNegocioException {
    public StockInsuficienteException(String mensaje) {
        super(mensaje);
    }
}
