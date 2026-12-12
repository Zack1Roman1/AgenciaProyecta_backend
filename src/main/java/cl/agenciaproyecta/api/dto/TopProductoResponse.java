package cl.agenciaproyecta.api.dto;

public record TopProductoResponse(Long productoId, String nombre, String marca, long unidades, long total) {}
