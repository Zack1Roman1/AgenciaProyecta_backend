package cl.agenciaproyecta.api.util;

import java.text.Normalizer;
import java.util.Locale;

/** Convierte títulos o nombres en slugs estables para URLs. */
public final class SlugUtil {

    private SlugUtil() {
    }

    public static String slugify(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
