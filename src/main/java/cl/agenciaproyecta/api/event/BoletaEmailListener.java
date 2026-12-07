package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.service.BoletaEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Envía la boleta recién después de confirmar el pedido. Si el SMTP falla, el
 * pedido no se revierte: el error queda en el log y puede reintentarse con
 * POST /api/v1/pedidos/{id}/boleta.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BoletaEmailListener {

    private final BoletaEmailService boletaEmailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alCrearPedido(PedidoCreadoEvent evento) {
        try {
            boletaEmailService.enviar(evento.boleta());
        } catch (RuntimeException e) {
            log.error("El pedido {} se guardó, pero la boleta no pudo enviarse a {}",
                    evento.boleta().pedidoId(), evento.boleta().correoContacto(), e);
        }
    }
}
