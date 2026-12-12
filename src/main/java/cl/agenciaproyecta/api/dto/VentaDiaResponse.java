package cl.agenciaproyecta.api.dto;

import java.time.LocalDate;

public record VentaDiaResponse(LocalDate fecha, long total) {}
