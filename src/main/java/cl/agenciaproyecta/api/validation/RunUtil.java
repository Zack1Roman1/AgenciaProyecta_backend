package cl.agenciaproyecta.api.validation;

import java.util.Locale;

public final class RunUtil {

    private RunUtil() {
    }

    /** Deja el RUN sin puntos, sin guion y con el dígito verificador en mayúscula. */
    public static String normalizar(String run) {
        if (run == null) {
            return null;
        }
        return run.replace(".", "")
                .replace("-", "")
                .replace(" ", "")
                .trim()
                .toUpperCase(Locale.ROOT);
    }

    /**
     * Valida un RUN normalizado de 7 a 9 caracteres: cuerpo numérico de 6 a 8
     * dígitos más dígito verificador (0-9 o K).
     */
    public static boolean esValido(String run) {
        String normalizado = normalizar(run);
        if (normalizado == null || normalizado.length() < 7 || normalizado.length() > 9) {
            return false;
        }

        String cuerpo = normalizado.substring(0, normalizado.length() - 1);
        String dv = normalizado.substring(normalizado.length() - 1);

        if (!cuerpo.matches("\\d{6,8}") || !dv.matches("[0-9K]")) {
            return false;
        }
        return calcularDv(Integer.parseInt(cuerpo)).equals(dv);
    }

    public static String calcularDv(int run) {
        int suma = 0;
        int multiplicador = 2;

        for (int n = run; n > 0; n /= 10) {
            suma += (n % 10) * multiplicador;
            multiplicador = (multiplicador == 7) ? 2 : multiplicador + 1;
        }

        int resultado = 11 - (suma % 11);

        if (resultado == 11) {
            return "0";
        }
        if (resultado == 10) {
            return "K";
        }
        return String.valueOf(resultado);
    }
}
