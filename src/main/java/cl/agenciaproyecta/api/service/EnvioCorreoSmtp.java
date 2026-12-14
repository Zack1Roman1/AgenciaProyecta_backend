package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;

/**
 * Envío por SMTP (Mailpit en local). En Railway los planes Free, Trial y Hobby bloquean
 * el SMTP saliente: allí se usa {@code app.correo.proveedor=mailgun}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(name = "app.correo.proveedor", havingValue = "smtp", matchIfMissing = true)
public class EnvioCorreoSmtp implements EnvioCorreo {

    private final JavaMailSender mailSender;

    @Override
    public void enviar(CorreoSaliente correo) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");  // multipart: texto plano + HTML
            helper.setFrom(correo.remitente(), correo.nombreRemitente());
            helper.setTo(correo.para());
            helper.setSubject(correo.asunto());
            helper.setText(correo.texto(), correo.html());
            mailSender.send(mensaje);
        } catch (MessagingException | MailException | UnsupportedEncodingException e) {
            log.error("Falló el envío SMTP a {}", correo.para(), e);
            throw new CorreoNoEnviadoException(correo.para(), e);
        }
    }
}
