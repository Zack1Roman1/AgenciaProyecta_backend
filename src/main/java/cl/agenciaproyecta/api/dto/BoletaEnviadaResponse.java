package cl.agenciaproyecta.api.dto;

/** Resultado del reenvío manual de la boleta. */
public record BoletaEnviadaResponse(
        Long pedidoId,
        String correo,
        String mensaje
) {
}
