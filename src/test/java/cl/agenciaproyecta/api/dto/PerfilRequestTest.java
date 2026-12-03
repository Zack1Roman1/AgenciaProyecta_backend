package cl.agenciaproyecta.api.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfilRequestTest {

    private static Validator validator;

    @BeforeAll
    static void crearValidador() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private static PerfilRequest crear(String run, LocalDate fecha, String telefono) {
        return new PerfilRequest(run, "Ana", "Pérez",
                fecha, "Calle Falsa 123", telefono, 13101);
    }

    private static PerfilRequest valido() {
        return crear("123456785", LocalDate.of(1990, 5, 20), "+56912345678");
    }

    private static Set<String> camposConError(PerfilRequest request) {
        Set<ConstraintViolation<PerfilRequest>> errores = validator.validate(request);
        return errores.stream()
                .map(e -> e.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

    @Test
    void datosValidosNoGeneranErrores() {
        assertTrue(camposConError(valido()).isEmpty());
    }

    @Test
    void todosLosCamposSonObligatorios() {
        PerfilRequest vacio = new PerfilRequest(null, null, null,
                null, null, null, null);
        assertEquals(7, camposConError(vacio).size());
    }

    @Test
    void digitoVerificadorQueNoCorrespondeEsInvalido() {
        assertEquals(Set.of("run"), camposConError(crear("123456789", LocalDate.of(1990, 5, 20), "+56912345678")));
    }

    @Test
    void fechaFuturaEsInvalida() {
        assertEquals(Set.of("fechaNacimiento"),
                camposConError(crear("123456785", LocalDate.now().plusDays(1), "+56912345678")));
    }

    @Test
    void telefonoConLetrasEsInvalido() {
        assertEquals(Set.of("telefono"),
                camposConError(crear("123456785", LocalDate.of(1990, 5, 20), "abc")));
    }
}
