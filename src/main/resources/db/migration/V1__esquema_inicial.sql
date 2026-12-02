-- -----------------------------------------------------
-- V1: esquema base de AgenciaProyecta
--
-- Incluye solo lo que usa la primera fase: usuarios y roles,
-- regiones y comunas, blogs con imágenes, contacto e imágenes.
-- El catálogo de perfumes se agrega en una migración posterior.
-- -----------------------------------------------------

CREATE TABLE region (
    id_region INT NOT NULL,
    nombre_region VARCHAR(255) NOT NULL,
    CONSTRAINT region_PK PRIMARY KEY (id_region),
    CONSTRAINT uk_region_nombre UNIQUE (nombre_region)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comuna (
    id_comuna INT NOT NULL,
    nombre_comuna VARCHAR(255) NOT NULL,
    region_id_region INT NOT NULL,
    CONSTRAINT comuna_PK PRIMARY KEY (id_comuna),
    CONSTRAINT uk_comuna_nombre UNIQUE (nombre_comuna)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tipo_usuario (
    id_tipo_usuario BIGINT AUTO_INCREMENT NOT NULL,
    nombre_tipo_usuario VARCHAR(255) NOT NULL UNIQUE,
    CONSTRAINT tipo_usuario_PK PRIMARY KEY (id_tipo_usuario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE usuario (
    id_usuario BIGINT AUTO_INCREMENT NOT NULL,
    run INT NOT NULL UNIQUE,
    run_dv CHAR(1) NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    apellidos VARCHAR(255) NOT NULL,
    correo VARCHAR(255) NOT NULL UNIQUE,
    fecha_nacimiento DATE NOT NULL,
    direccion VARCHAR(255) NOT NULL,
    telefono VARCHAR(15) NOT NULL,
    contrasenia VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    tipo_usuario_id_tipo_usuario BIGINT NOT NULL,
    comuna_id_comuna INT NOT NULL,
    CONSTRAINT usuario_PK PRIMARY KEY (id_usuario)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE blog (
    id_blog BIGINT AUTO_INCREMENT NOT NULL,
    usuario_id_usuario BIGINT NOT NULL,
    titulo VARCHAR(255) NOT NULL,
    contenido TEXT NOT NULL,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_creacion DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    imagen_principal_id BIGINT NULL,
    CONSTRAINT blog_PK PRIMARY KEY (id_blog)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE imagen_url (
    id_url BIGINT AUTO_INCREMENT NOT NULL,
    url VARCHAR(1000) NOT NULL,
    CONSTRAINT imagen_url_PK PRIMARY KEY (id_url),
    -- Índice por prefijo: utf8mb4 usa 4 bytes por carácter y un índice
    -- completo de 1000 caracteres supera el máximo de 3072 bytes.
    CONSTRAINT uk_imagen_url_url UNIQUE (url(768))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE blog_imagen (
    blog_id_blog BIGINT NOT NULL,
    imagen_id_url BIGINT NOT NULL,
    CONSTRAINT blog_imagen_PK PRIMARY KEY (blog_id_blog, imagen_id_url),
    CONSTRAINT blog_imagen_blog_FK FOREIGN KEY (blog_id_blog)
        REFERENCES blog (id_blog) ON DELETE CASCADE,
    CONSTRAINT blog_imagen_imagen_FK FOREIGN KEY (imagen_id_url)
        REFERENCES imagen_url (id_url) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE contacto (
    id_contacto BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    correo VARCHAR(250) NOT NULL,
    comentario VARCHAR(500) NOT NULL,
    CONSTRAINT contacto_PK PRIMARY KEY (id_contacto)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- -----------------------------------------------------
-- Claves foráneas
-- -----------------------------------------------------

ALTER TABLE comuna
    ADD CONSTRAINT comuna_region_FK FOREIGN KEY (region_id_region)
    REFERENCES region (id_region) ON DELETE RESTRICT;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_comuna_FK FOREIGN KEY (comuna_id_comuna)
    REFERENCES comuna (id_comuna) ON DELETE RESTRICT;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_tipo_usuario_FK FOREIGN KEY (tipo_usuario_id_tipo_usuario)
    REFERENCES tipo_usuario (id_tipo_usuario) ON DELETE RESTRICT;

ALTER TABLE blog
    ADD CONSTRAINT blog_usuario_FK FOREIGN KEY (usuario_id_usuario)
    REFERENCES usuario (id_usuario) ON DELETE RESTRICT;

ALTER TABLE blog
    ADD CONSTRAINT blog_imagen_principal_FK FOREIGN KEY (imagen_principal_id)
    REFERENCES imagen_url (id_url) ON DELETE SET NULL;
