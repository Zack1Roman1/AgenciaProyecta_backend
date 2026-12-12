-- V6: categorías = líneas (manda frontend).
-- - Agrega descripcion a categoria.
-- - Reemplaza las 9 categorías antiguas (mezcla género/temporada) por las 5 líneas.
-- - Reasigna perfume.categoria_id según la etiqueta LINEA ya existente.
-- - Retira el tipo LINEA de etiqueta para no duplicar información.

ALTER TABLE categoria
    ADD COLUMN descripcion VARCHAR(255) NULL;

-- 1) Nuevas categorías (ids temporales para evitar choque con 1-9).
INSERT INTO categoria (id, nombre, slug, orden, activo, descripcion) VALUES
    (101, 'Formales',            'formales',            1, TRUE,  'Fragancias clásicas y elegantes para el día a día.'),
    (102, 'Formales Amaderados', 'formales-amaderados', 2, TRUE,  'Formales con fondo de maderas, especias y cuero.'),
    (103, 'Juveniles',           'juveniles',           3, TRUE,  'Aromas frescos, dulces y frutales para todos los días.'),
    (104, 'Premium',             'premium',             4, TRUE,  'Línea de autor: composiciones intensas y exclusivas.'),
    (105, 'Tops',                'tops',                5, FALSE, 'Los más pedidos de la temporada, en edición limitada.');

-- 2) Reasignar perfumes por su etiqueta de tipo LINEA.
UPDATE perfume p
JOIN perfume_etiqueta pe ON pe.perfume_id = p.id
JOIN etiqueta e ON e.id = pe.etiqueta_id AND e.tipo = 'LINEA'
SET p.categoria_id = CASE e.nombre
    WHEN 'Formales'            THEN 101
    WHEN 'Formales Amaderados' THEN 102
    WHEN 'Juveniles'           THEN 103
    WHEN 'Premium'             THEN 104
    WHEN 'Tops'                THEN 105
    ELSE p.categoria_id
END;

-- 3) Eliminar categorías antiguas. Falla por FK si algún perfume quedó sin reasignar.
DELETE FROM categoria WHERE id BETWEEN 1 AND 9;

-- 4) Materializar ids finales 1-5 (los espera el frontend).
INSERT INTO categoria (id, nombre, slug, orden, activo, descripcion)
SELECT id - 100, nombre, slug, orden, activo, descripcion
FROM categoria WHERE id BETWEEN 101 AND 105;

UPDATE perfume SET categoria_id = categoria_id - 100 WHERE categoria_id BETWEEN 101 AND 105;

DELETE FROM categoria WHERE id BETWEEN 101 AND 105;

-- 5) Quitar LINEA de etiqueta (ya no se usa; la categoría cumple ese rol).
DELETE pe FROM perfume_etiqueta pe
JOIN etiqueta e ON e.id = pe.etiqueta_id
WHERE e.tipo = 'LINEA';

DELETE FROM etiqueta WHERE tipo = 'LINEA';

ALTER TABLE etiqueta DROP CHECK ck_etiqueta_tipo;
ALTER TABLE etiqueta ADD CONSTRAINT ck_etiqueta_tipo
    CHECK (tipo IN ('GENERO', 'FAMILIA', 'DESCRIPTOR'));
