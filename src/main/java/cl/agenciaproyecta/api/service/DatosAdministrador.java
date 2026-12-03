package cl.agenciaproyecta.api.service;

import java.time.LocalDate;

public record DatosAdministrador(
        String run,
        String nombre,
        String apellidos,
        String correo,
        String clave,
        LocalDate fechaNacimiento,
        String direccion,
        String telefono,
        Integer idComuna
) {
}
