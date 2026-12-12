-- V11: perfume.descuento pasa de TINYINT a INT.
-- La entidad Perfume declara `Integer descuento` y Hibernate (ddl-auto: validate)
-- rechaza el arranque con "found [tinyint], but expecting [integer]".
-- Se corrige con una migración nueva (y no editando V7) para no alterar el
-- checksum de una migración que ya se aplicó en bases existentes.
-- El CHECK ck_perfume_descuento (0 a 90) sigue vigente.

ALTER TABLE perfume
    MODIFY COLUMN descuento INT NOT NULL DEFAULT 0;
