package cl.agenciaproyecta.api.validation;

/**
 * Datos mínimos para validar un RUN normalizado.
 * Lo implementan los DTO que llevan RUN, para que {@link RunValido} sirva en más de uno.
 */
public interface ConRun {

    String run();
}
