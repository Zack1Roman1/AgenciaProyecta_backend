package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.AlmacenamientoProperties;
import cl.agenciaproyecta.api.exception.ArchivoNoValidoException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Valida la URL de una imagen externa. Solo se guarda la referencia (no se descarga nada), pero las
 * reglas ya son las de una futura descarga: solo https, sin credenciales ni hosts internos
 * (defensa frente a SSRF) y, opcionalmente, solo dominios permitidos.
 */
@Component
public class UrlImagenValidador {

    static final int LARGO_MAXIMO = 1000;
    private static final Pattern IPV4 = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}");
    private static final Pattern CARACTERES_PROHIBIDOS = Pattern.compile("[\\s\\p{Cntrl}]");

    private final List<String> dominiosPermitidos;

    public UrlImagenValidador(AlmacenamientoProperties props) {
        this.dominiosPermitidos = props.getDominiosPermitidos().stream()
                .map(d -> d.trim().toLowerCase(Locale.ROOT))
                .filter(d -> !d.isEmpty())
                .toList();
    }

    /** Devuelve la URL normalizada (sin espacios en los extremos) o lanza ArchivoNoValidoException (400). */
    public String validar(String url) {
        if (url == null || url.isBlank()) {
            throw invalida("La URL es obligatoria");
        }
        String limpia = url.trim();
        if (limpia.length() > LARGO_MAXIMO) {
            throw invalida("La URL no puede superar los " + LARGO_MAXIMO + " caracteres");
        }
        if (CARACTERES_PROHIBIDOS.matcher(limpia).find()) {
            throw invalida("La URL no puede tener espacios ni caracteres de control");
        }
        URI uri;
        try {
            uri = new URI(limpia);
        } catch (URISyntaxException e) {
            throw invalida("La URL no es válida");
        }
        // Rechaza http:, file:, data:, javascript: y cualquier otro esquema.
        if (uri.getScheme() == null || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw invalida("La URL debe usar https");
        }
        if (uri.getRawUserInfo() != null) {
            throw invalida("La URL no puede incluir usuario ni clave");
        }
        String hostCrudo = uri.getHost();
        if (hostCrudo == null || hostCrudo.isBlank()) {
            throw invalida("La URL no tiene un dominio válido");
        }
        final String host = hostCrudo.toLowerCase(Locale.ROOT);
        if (esHostInterno(host)) {
            throw invalida("La URL no puede apuntar a una dirección interna");
        }
        if (!dominiosPermitidos.isEmpty() && dominiosPermitidos.stream().noneMatch(d -> coincide(host, d))) {
            throw invalida("El dominio de la imagen no está permitido");
        }
        return limpia;
    }

    private static boolean coincide(String host, String dominio) {
        return host.equals(dominio) || host.endsWith("." + dominio);
    }

    private static boolean esHostInterno(String host) {
        return host.equals("localhost")
                || host.endsWith(".localhost")
                || host.endsWith(".local")
                || host.endsWith(".internal")
                || host.indexOf(':') >= 0          // IPv6 literal ([::1])
                || IPV4.matcher(host).matches();   // IPv4 literal
    }

    private static ArchivoNoValidoException invalida(String mensaje) {
        return new ArchivoNoValidoException(mensaje);
    }
}
