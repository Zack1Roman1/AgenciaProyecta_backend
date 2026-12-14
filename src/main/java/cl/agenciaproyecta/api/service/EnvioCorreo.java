package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;

/** Entrega un correo. Se elige con {@code app.correo.proveedor}: smtp (local, Mailpit) o mailgun (HTTPS). */
public interface EnvioCorreo {

    /** @throws CorreoNoEnviadoException si el proveedor no pudo entregarlo */
    void enviar(CorreoSaliente correo);
}
