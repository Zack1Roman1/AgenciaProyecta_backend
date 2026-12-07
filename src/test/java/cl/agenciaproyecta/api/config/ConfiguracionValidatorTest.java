package cl.agenciaproyecta.api.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfiguracionValidatorTest {

    private static final String JWT_VALIDO = "clave-de-firma-de-al-menos-32-bytes";
    private static final String GOOGLE_CLIENT_ID = "cliente-de-pruebas.apps.googleusercontent.com";

    @Test
    void aceptaConfiguracionValida() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", JWT_VALIDO)
                .withProperty("google.client-id", GOOGLE_CLIENT_ID);

        assertDoesNotThrow(() -> new ConfiguracionValidator(entorno).validar());
    }

    @Test
    void rechazaElPlaceholderDeJwt() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", "cambia_esta_clave_por_una_de_al_menos_32_caracteres")
                .withProperty("google.client-id", GOOGLE_CLIENT_ID);

        assertThrows(IllegalStateException.class,
                () -> new ConfiguracionValidator(entorno).validar());
    }

    @Test
    void rechazaJwtDemasiadoCorto() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", "corta")
                .withProperty("google.client-id", GOOGLE_CLIENT_ID);

        assertThrows(IllegalStateException.class,
                () -> new ConfiguracionValidator(entorno).validar());
    }

    @Test
    void rechazaClavesDeBaseDeDatosDeEjemplo() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", JWT_VALIDO)
                .withProperty("google.client-id", GOOGLE_CLIENT_ID)
                .withProperty("DB_PASSWORD", "CAMBIAR");

        assertThrows(IllegalStateException.class,
                () -> new ConfiguracionValidator(entorno).validar());
    }

    @Test
    void rechazaUnaClaveDeAdministradorDemasiadoCorta() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", JWT_VALIDO)
                .withProperty("google.client-id", GOOGLE_CLIENT_ID)
                .withProperty("ADMIN_PASSWORD", "corta");

        assertThrows(IllegalStateException.class,
                () -> new ConfiguracionValidator(entorno).validar());
    }

    @Test
    void rechazaLaFaltaDeGoogleClientId() {
        MockEnvironment entorno = new MockEnvironment()
                .withProperty("JWT_SECRET", JWT_VALIDO);

        assertThrows(IllegalStateException.class,
                () -> new ConfiguracionValidator(entorno).validar());
    }
}
