-- Asocia imágenes del catálogo a perfumes (portada/galería), igual que blog_imagen.
--
-- V1 ya crea una tabla perfume_imagen provisoria (PK compuesta, sin columna id)
-- que ninguna versión anterior usa ni llena. Esta migración la reemplaza por la
-- definición que usa la entidad PerfumeImagen (PK propia + UNIQUE perfume/imagen).
-- Sin este DROP, Flyway falla en una base nueva con "Table 'perfume_imagen'
-- already exists". Sus claves foráneas se eliminan junto con la tabla.
DROP TABLE perfume_imagen;

CREATE TABLE perfume_imagen (
    id BIGINT AUTO_INCREMENT NOT NULL,
    perfume_id BIGINT NOT NULL,
    imagen_id BIGINT NOT NULL,
    tipo VARCHAR(20) NOT NULL DEFAULT 'galeria',
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT perfume_imagen_PK PRIMARY KEY (id),
    CONSTRAINT uk_perfume_imagen UNIQUE (perfume_id, imagen_id),
    CONSTRAINT ck_perfume_imagen_tipo CHECK (tipo IN ('principal', 'galeria'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE perfume_imagen
    ADD CONSTRAINT perfume_imagen_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE CASCADE;

ALTER TABLE perfume_imagen
    ADD CONSTRAINT perfume_imagen_imagen_FK FOREIGN KEY (imagen_id)
    REFERENCES imagen (id) ON DELETE RESTRICT;

CREATE INDEX idx_perfume_imagen_perfume ON perfume_imagen (perfume_id);
CREATE INDEX idx_perfume_imagen_imagen ON perfume_imagen (imagen_id);
