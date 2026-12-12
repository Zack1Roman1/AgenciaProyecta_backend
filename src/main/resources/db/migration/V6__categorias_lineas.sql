-- V6: categorías = líneas (manda frontend).
-- - Agrega descripcion a categoria.
-- - Reemplaza las 9 categorías antiguas (mezcla género/temporada) por las 5 líneas.
-- - Reasigna perfume.categoria_id según la etiqueta LINEA ya existente.
-- - Retira el tipo LINEA de etiqueta para no duplicar información.
--
-- Orden de los pasos: nombre y slug de categoria son UNIQUE, así que las líneas
-- se crean primero con ids y nombres temporales (101-105), se reasignan los
-- perfumes, se borran las 9 antiguas, se crean las 5 definitivas con ids 1-5,
-- se pasan los perfumes a ellas y se borran las temporales.

ALTER TABLE categoria
    ADD COLUMN descripcion VARCHAR(255) NULL;

-- 1) Categorías temporales (ids 101-105, nombre/slug propios para no chocar con los UNIQUE).
INSERT INTO categoria (id, nombre, slug, orden, activo, descripcion) VALUES
    (101, 'tmp-formales',            'tmp-formales',            1, TRUE,  NULL),
    (102, 'tmp-formales-amaderados', 'tmp-formales-amaderados', 2, TRUE,  NULL),
    (103, 'tmp-juveniles',           'tmp-juveniles',           3, TRUE,  NULL),
    (104, 'tmp-premium',             'tmp-premium',             4, TRUE,  NULL),
    (105, 'tmp-tops',                'tmp-tops',                5, FALSE, NULL);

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

-- 4) Crear las categorías definitivas con los ids 1-5 (los espera el frontend).
INSERT INTO categoria (id, nombre, slug, orden, activo, descripcion) VALUES
    (1, 'Formales',            'formales',            1, TRUE,  'Fragancias clásicas y elegantes para el día a día.'),
    (2, 'Formales Amaderados', 'formales-amaderados', 2, TRUE,  'Formales con fondo de maderas, especias y cuero.'),
    (3, 'Juveniles',           'juveniles',           3, TRUE,  'Aromas frescos, dulces y frutales para todos los días.'),
    (4, 'Premium',             'premium',             4, TRUE,  'Línea de autor: composiciones intensas y exclusivas.'),
    (5, 'Tops',                'tops',                5, FALSE, 'Los más pedidos de la temporada, en edición limitada.');

UPDATE perfume SET categoria_id = categoria_id - 100 WHERE categoria_id BETWEEN 101 AND 105;

DELETE FROM categoria WHERE id BETWEEN 101 AND 105;

-- Las próximas categorías nuevas parten desde el 6.
ALTER TABLE categoria AUTO_INCREMENT = 6;

-- 5) Quitar LINEA de etiqueta (ya no se usa; la categoría cumple ese rol).
DELETE pe FROM perfume_etiqueta pe
JOIN etiqueta e ON e.id = pe.etiqueta_id
WHERE e.tipo = 'LINEA';

DELETE FROM etiqueta WHERE tipo = 'LINEA';

ALTER TABLE etiqueta DROP CHECK ck_etiqueta_tipo;
ALTER TABLE etiqueta ADD CONSTRAINT ck_etiqueta_tipo
    CHECK (tipo IN ('GENERO', 'FAMILIA', 'DESCRIPTOR'));
