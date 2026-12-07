package cl.agenciaproyecta.api.exception;

/** Falló el envío de la boleta por SMTP. El pedido ya está guardado y puede reenviarse. */
public class CorreoNoEnviadoException extends RuntimeException {

    public CorreoNoEnviadoException(String correo, Throwable causa) {
        super("No se pudo enviar la boleta a " + correo + "; el pedido quedó guardado y puedes reintentar el envío", causa);
    }
}
