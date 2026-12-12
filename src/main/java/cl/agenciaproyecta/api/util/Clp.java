package cl.agenciaproyecta.api.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Los montos viajan como enteros CLP en el JSON (contrato de paridad 3). En la base
 * siguen siendo DECIMAL(12,2); aquí se les quita la escala al construir las respuestas.
 */
public final class Clp {

    private Clp() {
    }

    public static BigDecimal entero(BigDecimal monto) {
        return monto == null ? null : monto.setScale(0, RoundingMode.HALF_UP);
    }
}
