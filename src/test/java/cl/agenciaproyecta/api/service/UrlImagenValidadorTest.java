package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.config.AlmacenamientoProperties;
import cl.agenciaproyecta.api.exception.ArchivoNoValidoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UrlImagenValidadorTest {

    private static UrlImagenValidador con(String... dominios) {
        AlmacenamientoProperties p = new AlmacenamientoProperties();
        p.setDominiosPermitidos(List.of(dominios));
        return new UrlImagenValidador(p);
    }

    @Test
    void aceptaHttpsYRecortaEspacios() {
        assertEquals("https://cdn.ejemplo.cl/a.jpg", con().validar("  https://cdn.ejemplo.cl/a.jpg "));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://cdn.ejemplo.cl/a.jpg", "file:///etc/passwd", "javascript:alert(1)", "data:image/png;base64,AAAA",
            "https://user:pass@cdn.ejemplo.cl/a.jpg", "https://localhost/a.jpg", "https://127.0.0.1/a.jpg",
            "https://[::1]/a.jpg", "https://servicio.internal/a.jpg", "https://impresora.local/a.jpg",
            "https://cdn.ejemplo.cl/a b.jpg", "", "   "})
    void rechazaUrlsPeligrosasOInvalidas(String url) {
        assertThrows(ArchivoNoValidoException.class, () -> con().validar(url));
    }

    @Test
    void rechazaUrlMuyLarga() {
        String larga = "https://cdn.ejemplo.cl/" + "a".repeat(1000);
        assertThrows(ArchivoNoValidoException.class, () -> con().validar(larga));
    }

    @Test
    void respetaLaListaDeDominiosYSusSubdominios() {
        UrlImagenValidador v = con("ejemplo.cl");
        assertEquals("https://img.ejemplo.cl/a.jpg", v.validar("https://img.ejemplo.cl/a.jpg"));
        assertEquals("https://ejemplo.cl/a.jpg", v.validar("https://ejemplo.cl/a.jpg"));
        assertThrows(ArchivoNoValidoException.class, () -> v.validar("https://malejemplo.cl/a.jpg"));
    }
}
