package cl.agenciaproyecta.api.service;

import cl.agenciaproyecta.api.entity.Pago;
import cl.agenciaproyecta.api.entity.Pedido;
import cl.agenciaproyecta.api.entity.PedidoItem;
import cl.agenciaproyecta.api.exception.StockInsuficienteException;
import cl.agenciaproyecta.api.repository.PerfumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Descuento y reposición de stock, atómicos e idempotentes por pago. */
@Service
@RequiredArgsConstructor
@Slf4j
public class StockService {

    private final PerfumeRepository perfumeRepository;

    /**
     * Descuenta el stock de cada ítem con un UPDATE condicional (stock >= cantidad).
     * Si algún ítem no alcanza lanza StockInsuficienteException y la transacción
     * del llamador se revierte completa. Devuelve false si el pago ya había descontado.
     */
    @Transactional
    public boolean descontarSiCorresponde(Pedido pedido, Pago pago) {
        if (pago.isStockDescontado()) {
            return false;
        }
        for (PedidoItem item : pedido.getItems()) {
            int filas = perfumeRepository.descontarStock(item.getPerfumeId(), item.getCantidad());
            if (filas == 0) {
                throw new StockInsuficienteException(
                        "No hay stock suficiente de '" + item.getNombre() + "' para confirmar el pago");
            }
        }
        pago.setStockDescontado(true);
        return true;
    }

    /** Repone el stock de un pago reembolsado, solo si antes se había descontado. */
    @Transactional
    public boolean reponerSiCorresponde(Pedido pedido, Pago pago) {
        if (!pago.isStockDescontado()) {
            return false;
        }
        for (PedidoItem item : pedido.getItems()) {
            perfumeRepository.reponerStock(item.getPerfumeId(), item.getCantidad());
        }
        pago.setStockDescontado(false);
        return true;
    }
}
