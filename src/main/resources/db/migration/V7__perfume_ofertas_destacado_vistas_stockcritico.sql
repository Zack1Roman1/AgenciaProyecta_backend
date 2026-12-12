-- V7: ofertas, destacado, novedad, vistas y stock crítico (contrato de paridad).

ALTER TABLE perfume
    ADD COLUMN descuento TINYINT NOT NULL DEFAULT 0,
    ADD COLUMN precio_oferta DECIMAL(12,2) NULL,
    ADD COLUMN destacado BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN novedad BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN vistas INT NOT NULL DEFAULT 0;

ALTER TABLE perfume
    ADD CONSTRAINT ck_perfume_descuento CHECK (descuento >= 0 AND descuento <= 90);

-- stock_critico: el seed lo dejó en 0, lo que hacía imposible marcar críticos.
UPDATE perfume SET stock_critico = 3 WHERE stock_critico = 0;
ALTER TABLE perfume ALTER COLUMN stock_critico SET DEFAULT 3;
