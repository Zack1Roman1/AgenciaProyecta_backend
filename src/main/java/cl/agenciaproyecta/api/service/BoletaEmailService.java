package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.BoletaPedido;
import cl.agenciaproyecta.api.exception.CorreoNoEnviadoException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Arma y envía la boleta del pedido al correo de contacto del checkout. */
@Service
@RequiredArgsConstructor
@Slf4j
public class BoletaEmailService {

    private static final Locale LOCALE_CL = Locale.of("es", "CL");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final JavaMailSender mailSender;

    @Value("${app.correo.remitente}")
    private String remitente;

    @Value("${app.correo.nombre-remitente}")
    private String nombreRemitente;

    public void enviar(BoletaPedido boleta) {
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, true, "UTF-8");  // multipart: texto plano + HTML

            helper.setFrom(remitente, nombreRemitente);
            helper.setTo(boleta.correoContacto());
            helper.setSubject("Boleta del pedido #" + boleta.pedidoId() + " · Agencia Proyecta");
            helper.setText(textoPlano(boleta), textoHtml(boleta));

            mailSender.send(mensaje);
            log.info("Boleta del pedido {} enviada a {}", boleta.pedidoId(), boleta.correoContacto());
        } catch (MessagingException | MailException | java.io.UnsupportedEncodingException e) {
            log.error("No se pudo enviar la boleta del pedido {} a {}",
                    boleta.pedidoId(), boleta.correoContacto(), e);
            throw new CorreoNoEnviadoException(boleta.correoContacto(), e);
        }
    }

    private String textoPlano(BoletaPedido boleta) {
        StringBuilder texto = new StringBuilder()
                .append("Agencia Proyecta\n")
                .append("Boleta del pedido #").append(boleta.pedidoId()).append("\n")
                .append("Fecha: ").append(FECHA.format(boleta.fecha())).append("\n\n")
                .append("Cliente: ").append(boleta.nombreContacto()).append("\n")
                .append("Correo: ").append(boleta.correoContacto()).append("\n")
                .append("Teléfono: ").append(boleta.telefonoContacto()).append("\n")
                .append("Entrega: ").append(boleta.direccionEntrega()).append(", ")
                .append(boleta.comuna()).append(", ").append(boleta.region()).append("\n\n");

        for (BoletaPedido.ItemBoleta item : boleta.items()) {
            texto.append("- ").append(item.nombre())
                    .append(" (").append(item.codigo()).append(", ").append(item.ml()).append(" ml)")
                    .append(" x ").append(item.cantidad())
                    .append(" = ").append(monto(item.subtotal())).append("\n");
        }

        return texto.append("\nSubtotal: ").append(monto(boleta.subtotal()))
                .append("\nAhorro (ya incluido en los precios): ").append(monto(boleta.descuento()))
                .append("\nEnvío: ").append(monto(boleta.envio()))
                .append("\nTotal: ").append(monto(boleta.total()))
                .append("\n\nGracias por tu compra.\n")
                .toString();
    }

    private String textoHtml(BoletaPedido boleta) {
        StringBuilder filas = new StringBuilder();
        for (BoletaPedido.ItemBoleta item : boleta.items()) {
            filas.append("<tr>")
                    .append("<td>").append(e(item.nombre())).append("<br><small>")
                    .append(e(item.codigo())).append(" · ").append(item.ml()).append(" ml</small></td>")
                    .append("<td style=\"text-align:center\">").append(item.cantidad()).append("</td>")
                    .append("<td style=\"text-align:right\">").append(monto(item.precioUnitario())).append("</td>")
                    .append("<td style=\"text-align:right\">").append(monto(item.subtotal())).append("</td>")
                    .append("</tr>");
        }

        return """
                <!doctype html>
                <html lang="es">
                <body style="font-family:Arial,Helvetica,sans-serif;color:#222;line-height:1.5">
                  <h2 style="margin-bottom:4px">Agencia Proyecta</h2>
                  <p style="margin-top:0">Boleta del pedido <strong>#%d</strong><br>
                     Fecha: %s</p>
                  <p><strong>Cliente:</strong> %s<br>
                     <strong>Correo:</strong> %s<br>
                     <strong>Teléfono:</strong> %s<br>
                     <strong>Entrega:</strong> %s, %s, %s</p>
                  <table style="width:100%%;border-collapse:collapse" border="1" cellpadding="6">
                    <thead style="background:#f2f2f2">
                      <tr><th align="left">Perfume</th><th>Cantidad</th><th align="right">Precio</th><th align="right">Subtotal</th></tr>
                    </thead>
                    <tbody>%s</tbody>
                  </table>
                  <p style="text-align:right">
                    Subtotal: %s<br>
                    Ahorro (ya incluido en los precios): %s<br>
                    Envío: %s<br>
                    <strong>Total: %s</strong>
                  </p>
                  <p>Gracias por tu compra.</p>
                </body>
                </html>
                """.formatted(
                boleta.pedidoId(),
                FECHA.format(boleta.fecha()),
                e(boleta.nombreContacto()),
                e(boleta.correoContacto()),
                e(boleta.telefonoContacto()),
                e(boleta.direccionEntrega()),
                e(boleta.comuna()),
                e(boleta.region()),
                filas,
                monto(boleta.subtotal()),
                monto(boleta.descuento()),
                monto(boleta.envio()),
                monto(boleta.total()));
    }

    private static String monto(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(LOCALE_CL).format(valor);
    }

    private static String e(String valor) {
        return HtmlUtils.htmlEscape(valor == null ? "" : valor);
    }
}
