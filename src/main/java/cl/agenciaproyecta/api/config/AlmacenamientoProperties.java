package cl.agenciaproyecta.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/** Configuración "uploads.*": proveedor de almacenamiento y reglas de imágenes por URL. */
@ConfigurationProperties("uploads")
@Getter
@Setter
public class AlmacenamientoProperties {

    public static final String LOCAL = "local";
    public static final String S3 = "s3";

    /** local (carpeta UPLOADS_DIR) | s3 (bucket compatible con S3). */
    private String proveedor = LOCAL;

    private final S3Config s3 = new S3Config();

    /**
     * Dominios permitidos para imágenes registradas por URL (POST /imagenes/url). Vacío = cualquier
     * dominio https. Un dominio permite también sus subdominios.
     */
    private List<String> dominiosPermitidos = new ArrayList<>();

    public boolean esS3() {
        return S3.equals(proveedor);
    }

    public void validar() {
        if (!LOCAL.equals(proveedor) && !S3.equals(proveedor)) {
            throw new IllegalStateException("UPLOADS_PROVEEDOR debe ser local o s3");
        }
        if (esS3()) {
            exigir(s3.getEndpoint(), "S3_ENDPOINT");
            exigir(s3.getBucket(), "S3_BUCKET");
            exigir(s3.getAccessKey(), "S3_ACCESS_KEY");
            exigir(s3.getSecretKey(), "S3_SECRET_KEY");
            if (StringUtils.hasText(s3.getUrlPublica()) && !s3.getUrlPublica().trim().startsWith("https://")) {
                throw new IllegalStateException("S3_URL_PUBLICA debe empezar con https://");
            }
        }
    }

    private static void exigir(String valor, String variable) {
        if (!StringUtils.hasText(valor)) {
            throw new IllegalStateException(variable + " es obligatoria con UPLOADS_PROVEEDOR=s3");
        }
    }

    @Getter
    @Setter
    public static class S3Config {
        private String endpoint = "";
        private String bucket = "";
        private String region = "auto";
        private String accessKey = "";
        private String secretKey = "";
        /** Base pública (https) del bucket o de su CDN. Vacío = bucket privado servido por la API. */
        private String urlPublica = "";
        /** true para MinIO y similares; los buckets de Railway usan estilo virtual-hosted (false). */
        private boolean pathStyle = false;
    }
}
