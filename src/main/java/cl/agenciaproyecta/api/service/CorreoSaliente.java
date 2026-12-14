package cl.agenciaproyecta.api.service;

/** Mensaje ya armado, independiente del proveedor que lo entregue (SMTP o API de Mailgun). */
public record CorreoSaliente(
        String remitente,
        String nombreRemitente,
        String para,
        String asunto,
        String texto,
        String html
) {
}
