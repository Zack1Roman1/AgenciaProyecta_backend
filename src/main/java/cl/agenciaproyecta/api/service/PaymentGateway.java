package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;

/** Abstracción de la pasarela: el controlador y PagoService nunca hablan con Mercado Pago directo. */
public interface PaymentGateway {

    SesionPago crearSesion(Pedido pedido, Pago pago);

    /** Consulta el pago real en la pasarela (id de pago de Mercado Pago). */
    ResultadoPago consultar(String referenciaExterna);

    ResultadoPago resolverSimulado(String referenciaExterna, ResultadoSimulado resultado);

    /** Devuelve el dinero de un pago aprobado. */
    void reembolsar(String referenciaExterna);

    boolean soportaSimulacion();
}
