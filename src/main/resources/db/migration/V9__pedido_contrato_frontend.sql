-- Paridad pedidos/pagos (PROMPT_1 4.9): estados en femenino, numero visible,
-- costo de envio y snapshots de marca/familia en items.

-- 1) Estados del pedido: pagado/enviado/entregado -> pagada/enviada/entregada.
ALTER TABLE pedido DROP CHECK ck_pedido_estado;

UPDATE pedido SET estado = 'pagada'    WHERE estado = 'pagado';
UPDATE pedido SET estado = 'enviada'   WHERE estado = 'enviado';
UPDATE pedido SET estado = 'entregada' WHERE estado = 'entregado';

ALTER TABLE pedido
    ADD CONSTRAINT ck_pedido_estado CHECK (
        estado IN ('pendiente', 'pagada', 'preparando', 'enviada', 'entregada', 'cancelada')
    );

-- 2) Numero de orden visible (10000 + id) y envio.
--    numero queda nullable+unique a nivel columna porque el id se conoce tras insertar;
--    el servicio lo asigna siempre como 10000 + id.
ALTER TABLE pedido
    ADD COLUMN numero BIGINT NULL AFTER id,
    ADD COLUMN envio DECIMAL(12,2) NOT NULL DEFAULT 0.00 AFTER descuento;

UPDATE pedido SET numero = 10000 + id WHERE numero IS NULL;

ALTER TABLE pedido
    ADD CONSTRAINT uk_pedido_numero UNIQUE (numero);

-- 3) Snapshots de marca/familia en el detalle (reportes y boleta).
ALTER TABLE pedido_item
    ADD COLUMN marca VARCHAR(150) NOT NULL DEFAULT '' AFTER nombre,
    ADD COLUMN familia VARCHAR(100) NULL AFTER marca;

-- Rellena marca desde el catálogo cuando aún existe el perfume.
UPDATE pedido_item pi
JOIN perfume p ON p.id = pi.perfume_id
JOIN marca m ON m.id = p.marca_id
SET pi.marca = m.nombre
WHERE pi.marca = '';

-- Rellena familia desde la etiqueta principal de tipo FAMILIA.
UPDATE pedido_item pi
JOIN perfume_etiqueta pe ON pe.perfume_id = pi.perfume_id AND pe.es_principal = TRUE
JOIN etiqueta e ON e.id = pe.etiqueta_id AND e.tipo = 'FAMILIA'
SET pi.familia = e.nombre
WHERE pi.familia IS NULL;
