-- V8: agrega género Mixto si no existe.
INSERT INTO etiqueta (nombre, tipo, orden, activo)
SELECT 'Mixto', 'GENERO', 0, TRUE
WHERE NOT EXISTS (
    SELECT 1 FROM etiqueta WHERE nombre = 'Mixto' AND tipo = 'GENERO'
);
