package cl.agenciaproyecta.api.dto;

import jakarta.validation.constraints.NotNull;

public record SimuladoResolverRequest(@NotNull ResultadoSimulado resultado) {
}
