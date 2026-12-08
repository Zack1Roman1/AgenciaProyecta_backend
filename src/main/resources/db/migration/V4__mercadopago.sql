-- Pago con Mercado Pago (Checkout Pro) y pasarela simulada.
-- No se edita V1..V3: todo cambio nuevo va en esta migración.
-- Requiere MySQL >= 8.0.16 (CHECK aplicados y ALTER TABLE ... DROP CHECK).

-- 1) El método 'mercadopago' pasa a ser válido (el CHECK de V1 no lo incluye).
ALTER TABLE pago DROP CHECK ck_pago_metodo;

ALTER TABLE pago
    ADD CONSTRAINT ck_pago_metodo CHECK (
        metodo IN ('tarjeta', 'transferencia', 'efectivo', 'webpay', 'mercadopago')
    );

-- 2) Datos de la pasarela.
--    referencia_externa : id del pago en la pasarela (payment id de Mercado Pago, o
--                         token SIM-... en modo simulado). Único: un id no sirve para dos pagos.
--    preferencia_id     : id de la preferencia de Checkout Pro.
--    estado_externo     : último estado informado por la pasarela (approved, rejected...).
--    payload_resumen    : resumen corto sin datos personales ni de tarjeta.
--    stock_descontado   : marca de idempotencia; el stock se descuenta una sola vez por pago.
ALTER TABLE pago
    ADD COLUMN referencia_externa VARCHAR(255) NULL AFTER referencia,
    ADD COLUMN preferencia_id VARCHAR(255) NULL AFTER referencia_externa,
    ADD COLUMN estado_externo VARCHAR(50) NULL AFTER preferencia_id,
    ADD COLUMN payload_resumen VARCHAR(500) NULL AFTER estado_externo,
    ADD COLUMN stock_descontado TINYINT(1) NOT NULL DEFAULT 0 AFTER payload_resumen,
    ADD COLUMN actualizado_at DATETIME(6) NULL AFTER stock_descontado;

ALTER TABLE pago
    ADD CONSTRAINT uk_pago_referencia_externa UNIQUE (referencia_externa);

-- idx_pago_pedido ya existe desde V1; solo falta el índice por estado.
CREATE INDEX idx_pago_estado ON pago (estado);
