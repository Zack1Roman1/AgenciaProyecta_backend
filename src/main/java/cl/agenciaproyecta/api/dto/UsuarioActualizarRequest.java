package cl.agenciaproyecta.api.dto;

import cl.agenciaproyecta.api.validation.ConRun;
import cl.agenciaproyecta.api.validation.RunValido;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

/** Edición de un usuario por el administrador. No cambia la clave ni el rol (tienen su propio endpoint). */
@RunValido
public record UsuarioActualizarRequest(

        @NotBlank(message = "El RUN es obligatorio")
        @Size(min = 7, max = 9, message = "El RUN debe tener entre 7 y 9 caracteres")
        @Pattern(regexp = "\\d{6,8}[0-9kK]", message = "El RUN debe tener un cuerpo numérico y un dígito verificador")
        String run,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre no puede superar los 255 caracteres")
        String nombre,

        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 255, message = "Los apellidos no pueden superar los 255 caracteres")
        String apellidos,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 255, message = "El correo no puede superar los 255 caracteres")
        String correo,

        @NotNull(message = "La fecha de nacimiento es obligatoria")
        @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
        LocalDate fechaNacimiento,

        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 255, message = "La dirección no puede superar los 255 caracteres")
        String direccion,

        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(regexp = "\\+?[0-9]{8,14}", message = "El teléfono debe tener entre 8 y 14 dígitos, con + opcional")
        String telefono,

        @NotNull(message = "La comuna es obligatoria")
        Integer idComuna
) implements ConRun {

    @Override
    public String toString() {
        return "UsuarioActualizarRequest[correo=" + correo + ", run=" + run + "]";
    }
}
