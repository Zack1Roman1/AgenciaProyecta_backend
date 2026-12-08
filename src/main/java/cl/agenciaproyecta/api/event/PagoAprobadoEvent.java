package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.dto.BoletaPedido;

/** Se publica dentro de la transacción de aprobación; la boleta sale tras el commit. */
public record PagoAprobadoEvent(BoletaPedido boleta) {
}
