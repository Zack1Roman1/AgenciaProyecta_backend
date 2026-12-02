package cl.agenciaproyecta.api.dto;

public record AuthResponse(
        String token,
        String tipo,
        String correo,
        String rol
) {
}
