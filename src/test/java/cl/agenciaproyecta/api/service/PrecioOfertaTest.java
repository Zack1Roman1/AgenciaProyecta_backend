package cl.agenciaproyecta.api.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PrecioOfertaTest {

    private static BigDecimal oferta(String precio, Integer d) {
        return PerfumeService.calcularPrecioOferta(new BigDecimal(precio), d);
    }

    @Test
    void redondeaAlMilYRestaDiez() {
        assertEquals(0, new BigDecimal("89990").compareTo(oferta("100000", 10)));
        assertEquals(0, new BigDecimal("9990").compareTo(oferta("20000", 50)));
    }

    @Test
    void nuncaBajaDe9990() {
        assertEquals(0, new BigDecimal("9990").compareTo(oferta("10000", 50)));
    }

    @Test
    void sinDescuentoNoHayOferta() {
        assertNull(oferta("100000", 0));
        assertNull(oferta("100000", null));
        assertNull(PerfumeService.calcularPrecioOferta(null, 10));
    }
}
