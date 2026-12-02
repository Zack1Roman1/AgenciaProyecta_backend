package cl.agenciaproyecta.api.dto;

public record ContactoResponse(
        Long id,
        String nombre,
        String correo,
        String comentario
) {
}
