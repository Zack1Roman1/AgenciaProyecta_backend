package cl.agenciaproyecta.api.event;

import cl.agenciaproyecta.api.repository.PedidoRepository;
import cl.agenciaproyecta.api.service.BoletaEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.LocalDateTime;

/**
 * Envía la boleta cuando el pago queda aprobado (y solo entonces: un pedido sin pagar no genera boleta).
 * Corre después del commit y en otro hilo, así el correo no retrasa la respuesta del webhook.
 * Es idempotente: el envío se reserva en la base (pedido.boleta_enviada_at), de modo que una
 * notificación repetida no manda la boleta dos veces. Si el SMTP falla, la reserva se libera,
 * el pago ya quedó aprobado y la boleta puede reenviarse con POST /api/v1/pedidos/{id}/boleta.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PagoAprobadoListener {

    private final BoletaEmailService boletaEmailService;
    private final PedidoRepository pedidoRepository;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alAprobarPago(PagoAprobadoEvent evento) {
        Long pedidoId = evento.boleta().pedidoId();
        if (pedidoRepository.reservarEnvioBoleta(pedidoId, LocalDateTime.now()) == 0) {
            log.info("La boleta del pedido {} ya fue enviada; no se repite", pedidoId);
            return;
        }
        try {
            boletaEmailService.enviar(evento.boleta());
        } catch (RuntimeException e) {
            pedidoRepository.liberarEnvioBoleta(pedidoId);
            log.error("El pago del pedido {} quedó aprobado, pero la boleta no pudo enviarse a {}",
                    pedidoId, evento.boleta().correoContacto(), e);
        }
    }
}
