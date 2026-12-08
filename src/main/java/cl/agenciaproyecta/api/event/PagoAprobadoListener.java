package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.service.BoletaEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Envía la boleta pagada después del commit. Si el SMTP falla, el pago ya quedó aprobado. */
@Component
@RequiredArgsConstructor
@Slf4j
public class PagoAprobadoListener {

    private final BoletaEmailService boletaEmailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alAprobarPago(PagoAprobadoEvent evento) {
        try {
            boletaEmailService.enviar(evento.boleta());
        } catch (RuntimeException e) {
            log.error("El pago del pedido {} quedó aprobado, pero la boleta no pudo enviarse a {}",
                    evento.boleta().pedidoId(), evento.boleta().correoContacto(), e);
        }
    }
}
