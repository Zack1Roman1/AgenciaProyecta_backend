-- V15: marca de envío de la boleta por correo.
-- La boleta se manda cuando el pago queda aprobado; esta columna evita enviarla dos veces
-- (webhook repetido, reintentos de Mercado Pago). NULL = aún no enviada.

ALTER TABLE pedido
    ADD COLUMN boleta_enviada_at DATETIME NULL;
