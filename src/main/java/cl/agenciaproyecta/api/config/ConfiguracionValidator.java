package cl.agenciaproyecta.api.config;

import cl.agenciaproyecta.api.util.ValidadorClaves;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

/**
 * Falla el arranque si se copió .env.example sin cambiar los valores de ejemplo.
 * Nunca muestra el valor de una clave: solo el nombre de la variable.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ConfiguracionValidator {

    private static final int BYTES_MINIMOS_JWT = 32;

    private final Environment environment;

    @PostConstruct
    public void validar() {
        validarPlaceholder("JWT_SECRET");
        validarPlaceholder("DB_PASSWORD");
        validarPlaceholder("MIGRATOR_PASSWORD");
        validarPlaceholder("APP_DB_PASSWORD");
        validarPlaceholder("ADMIN_PASSWORD");

        String jwt = environment.getProperty("JWT_SECRET");
        if (!StringUtils.hasText(jwt)) {
            throw new IllegalStateException("JWT_SECRET es obligatoria");
        }
        if (jwt.getBytes(StandardCharsets.UTF_8).length < BYTES_MINIMOS_JWT) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 bytes");
        }

        String adminPassword = environment.getProperty("ADMIN_PASSWORD");
        if (StringUtils.hasText(adminPassword)) {
            ValidadorClaves.validar("ADMIN_PASSWORD", adminPassword);
        }

        String googleClientId = environment.getProperty("google.client-id");
        if (!StringUtils.hasText(googleClientId)) {
            throw new IllegalStateException(
                    "GOOGLE_CLIENT_ID es obligatoria para verificar el login con Google");
        }

        avisarSiElCorreoNoEstaConfigurado();
    }

    /** En producción un SMTP en localhost significa que MAIL_HOST no se definió: las boletas no saldrían. */
    private void avisarSiElCorreoNoEstaConfigurado() {
        boolean produccion = java.util.Arrays.asList(environment.getActiveProfiles()).contains("prod");
        String host = environment.getProperty("spring.mail.host");
        if (produccion && (!StringUtils.hasText(host) || "localhost".equals(host) || "127.0.0.1".equals(host))) {
            log.warn("MAIL_HOST no está configurado: en producción las boletas no se podrán enviar por correo "
                    + "(define MAIL_HOST, MAIL_PORT, MAIL_USER, MAIL_PASSWORD, MAIL_SMTP_AUTH, MAIL_STARTTLS y MAIL_FROM)");
        }
    }

    private void validarPlaceholder(String nombreVariable) {
        String valor = environment.getProperty(nombreVariable);
        if (ValidadorClaves.esPlaceholder(valor)) {
            throw new IllegalStateException(
                    nombreVariable + " conserva el valor de ejemplo de .env.example; genera uno real");
        }
    }
}
