package cl.agenciaproyecta.api.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class RunValidoValidator implements ConstraintValidator<RunValido, ConRun> {

    @Override
    public boolean isValid(ConRun request, ConstraintValidatorContext context) {
        if (request == null || request.run() == null || request.run().isBlank()) {
            return true;
        }

        boolean correcto = RunUtil.esValido(request.run());

        if (!correcto) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("run")
                    .addConstraintViolation();
        }
        return correcto;
    }
}
