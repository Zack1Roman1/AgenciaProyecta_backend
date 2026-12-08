package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.dto.ResultadoSimulado;
import cl.agenciaproyecta.api.entity.EstadoPago;
import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;

import java.util.UUID;

/** Pasarela local para demos: no usa red ni credenciales. */
public class SimulatedPaymentGateway implements PaymentGateway {

    public static final String PREFIJO = "SIM-";

    @Override
    public SesionPago crearSesion(Pedido pedido, Pago pago) {
        String token = PREFIJO + UUID.randomUUID();
        return new SesionPago("simulado", "/pago/simulado/" + token, null, token);
    }

    @Override
    public ResultadoPago consultar(String referenciaExterna) {
        return new ResultadoPago(referenciaExterna, EstadoPago.pendiente, "simulated_pending",
                null, null, "simulado");
    }

    @Override
    public ResultadoPago resolverSimulado(String referenciaExterna, ResultadoSimulado resultado) {
        EstadoPago estado = switch (resultado) {
            case aprobado -> EstadoPago.aprobado;
            case rechazado -> EstadoPago.rechazado;
            case pendiente -> EstadoPago.pendiente;
        };
        return new ResultadoPago(referenciaExterna, estado, "simulated_" + resultado.name(),
                null, null, "pago simulado: " + resultado.name());
    }

    @Override
    public void reembolsar(String referenciaExterna) {
        // Nada que devolver: el dinero nunca existió.
    }

    @Override
    public boolean soportaSimulacion() {
        return true;
    }
}
