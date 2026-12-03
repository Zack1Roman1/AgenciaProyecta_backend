-- -----------------------------------------------------
-- V1: esquema inicial de AgenciaProyecta
--
-- Modelo canónico: PK "id", FK "<tabla>_id", snake_case.
-- El catálogo se vende por unidad: cada fila de perfume es una
-- presentación con su propio ml, stock, SKU y precio.
--
-- No existen coleccion, coleccion_item, genero, linea ni producto.
-- Hombre, mujer, juvenil, premium, etc. son etiquetas N:M.
-- -----------------------------------------------------

CREATE TABLE rol (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    CONSTRAINT rol_PK PRIMARY KEY (id),
    CONSTRAINT uk_rol_nombre UNIQUE (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE region (
    id INT NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    CONSTRAINT region_PK PRIMARY KEY (id),
    CONSTRAINT uk_region_nombre UNIQUE (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE comuna (
    id INT NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    region_id INT NOT NULL,
    CONSTRAINT comuna_PK PRIMARY KEY (id),
    CONSTRAINT uk_comuna_nombre UNIQUE (nombre)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE usuario (
    id BIGINT AUTO_INCREMENT NOT NULL,
    run VARCHAR(9) NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    apellidos VARCHAR(255) NOT NULL,
    correo VARCHAR(255) NOT NULL,
    fecha_nacimiento DATE NOT NULL,
    direccion VARCHAR(255) NOT NULL,
    telefono VARCHAR(15) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    rol_id BIGINT NOT NULL,
    comuna_id INT NOT NULL,
    -- Único timestamp de baja lógica de la cuenta.
    deleted_at DATETIME(6) NULL,
    CONSTRAINT usuario_PK PRIMARY KEY (id),
    CONSTRAINT uk_usuario_run UNIQUE (run),
    CONSTRAINT uk_usuario_correo UNIQUE (correo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- -----------------------------------------------------
-- Catálogo olfativo
-- -----------------------------------------------------

CREATE TABLE marca (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT marca_PK PRIMARY KEY (id),
    CONSTRAINT uk_marca_nombre UNIQUE (nombre),
    CONSTRAINT uk_marca_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE categoria (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    color CHAR(7) NOT NULL,
    precio_base DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    orden INT NOT NULL DEFAULT 0,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT categoria_PK PRIMARY KEY (id),
    CONSTRAINT uk_categoria_nombre UNIQUE (nombre),
    CONSTRAINT uk_categoria_slug UNIQUE (slug),
    CONSTRAINT ck_categoria_color CHECK (color REGEXP '^#[0-9A-Fa-f]{6}$'),
    CONSTRAINT ck_categoria_precio CHECK (precio_base >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE etiqueta (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT etiqueta_PK PRIMARY KEY (id),
    CONSTRAINT uk_etiqueta_nombre_tipo UNIQUE (nombre, tipo),
    CONSTRAINT ck_etiqueta_tipo CHECK (tipo IN ('GENERO', 'LINEA', 'FAMILIA', 'DESCRIPTOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE nota (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(150) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    CONSTRAINT nota_PK PRIMARY KEY (id),
    CONSTRAINT uk_nota_nombre UNIQUE (nombre),
    CONSTRAINT uk_nota_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE imagen (
    id BIGINT AUTO_INCREMENT NOT NULL,
    ruta VARCHAR(1000) NOT NULL,
    alt VARCHAR(255) NULL,
    CONSTRAINT imagen_PK PRIMARY KEY (id),
    -- Índice por prefijo: utf8mb4 usa 4 bytes por carácter y un índice
    -- completo de 1000 caracteres supera el máximo de 3072 bytes.
    CONSTRAINT uk_imagen_ruta UNIQUE (ruta(768))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE perfume (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(255) NOT NULL,
    slug VARCHAR(300) NOT NULL,
    marca_id BIGINT NOT NULL,
    categoria_id BIGINT NOT NULL,
    descripcion TEXT NULL,
    ml INT NOT NULL DEFAULT 0,
    codigo VARCHAR(60) NOT NULL,
    precio_individual DECIMAL(12,2) NULL,
    moneda CHAR(3) NOT NULL DEFAULT 'CLP',
    stock INT NOT NULL DEFAULT 0,
    stock_critico INT NOT NULL DEFAULT 0,
    temporada VARCHAR(20) NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    -- Único timestamp de baja lógica del catálogo.
    deleted_at DATETIME(6) NULL,
    CONSTRAINT perfume_PK PRIMARY KEY (id),
    CONSTRAINT uk_perfume_slug UNIQUE (slug),
    CONSTRAINT uk_perfume_codigo UNIQUE (codigo),
    -- ml = 0 identifica un borrador aún no vendible.
    CONSTRAINT ck_perfume_ml CHECK (ml >= 0),
    CONSTRAINT ck_perfume_precio CHECK (precio_individual IS NULL OR precio_individual >= 0),
    CONSTRAINT ck_perfume_stock CHECK (stock >= 0 AND stock_critico >= 0),
    CONSTRAINT ck_perfume_temporada CHECK (
        temporada IS NULL OR temporada IN ('primavera', 'verano', 'otono', 'invierno', 'todo_el_ano')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE perfume_etiqueta (
    perfume_id BIGINT NOT NULL,
    etiqueta_id BIGINT NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    es_principal BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT perfume_etiqueta_PK PRIMARY KEY (perfume_id, etiqueta_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE perfume_nota (
    perfume_id BIGINT NOT NULL,
    nota_id BIGINT NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT perfume_nota_PK PRIMARY KEY (perfume_id, nota_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE perfume_imagen (
    perfume_id BIGINT NOT NULL,
    imagen_id BIGINT NOT NULL,
    tipo VARCHAR(20) NOT NULL DEFAULT 'galeria',
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT perfume_imagen_PK PRIMARY KEY (perfume_id, imagen_id),
    CONSTRAINT ck_perfume_imagen_tipo CHECK (tipo IN ('principal', 'galeria'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- -----------------------------------------------------
-- Ventas
-- -----------------------------------------------------

CREATE TABLE pedido (
    id BIGINT AUTO_INCREMENT NOT NULL,
    usuario_id BIGINT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'pendiente',
    subtotal DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    descuento DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    nombre_contacto VARCHAR(255) NOT NULL,
    correo_contacto VARCHAR(255) NOT NULL,
    telefono_contacto VARCHAR(15) NOT NULL,
    direccion_entrega VARCHAR(255) NOT NULL,
    comuna_id INT NOT NULL,
    -- Fecha de creación y último cambio de estado: auditoría de la venta.
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pedido_PK PRIMARY KEY (id),
    CONSTRAINT ck_pedido_estado CHECK (
        estado IN ('pendiente', 'pagado', 'preparando', 'enviado', 'entregado', 'cancelado')
    ),
    CONSTRAINT ck_pedido_montos CHECK (subtotal >= 0 AND descuento >= 0 AND total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pedido_item (
    id BIGINT AUTO_INCREMENT NOT NULL,
    pedido_id BIGINT NOT NULL,
    perfume_id BIGINT NOT NULL,
    -- Datos congelados al momento de la compra.
    nombre VARCHAR(255) NOT NULL,
    codigo VARCHAR(60) NOT NULL,
    ml INT NOT NULL,
    precio_unitario DECIMAL(12,2) NOT NULL,
    cantidad INT NOT NULL,
    subtotal DECIMAL(12,2) NOT NULL,
    CONSTRAINT pedido_item_PK PRIMARY KEY (id),
    CONSTRAINT ck_pedido_item_cantidad CHECK (cantidad > 0),
    CONSTRAINT ck_pedido_item_montos CHECK (precio_unitario >= 0 AND subtotal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE pago (
    id BIGINT AUTO_INCREMENT NOT NULL,
    pedido_id BIGINT NOT NULL,
    metodo VARCHAR(30) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'pendiente',
    monto DECIMAL(12,2) NOT NULL,
    referencia VARCHAR(255) NULL,
    -- Cada intento de pago es un registro nuevo.
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT pago_PK PRIMARY KEY (id),
    CONSTRAINT ck_pago_metodo CHECK (metodo IN ('tarjeta', 'transferencia', 'efectivo', 'webpay')),
    CONSTRAINT ck_pago_estado CHECK (estado IN ('pendiente', 'aprobado', 'rechazado', 'reembolsado')),
    CONSTRAINT ck_pago_monto CHECK (monto >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- -----------------------------------------------------
-- Contenido y generador de catálogos
-- -----------------------------------------------------

CREATE TABLE blog (
    id BIGINT AUTO_INCREMENT NOT NULL,
    usuario_id BIGINT NOT NULL,
    titulo VARCHAR(255) NOT NULL,
    slug VARCHAR(300) NOT NULL,
    descripcion_corta VARCHAR(500) NULL,
    contenido TEXT NOT NULL,
    visible BOOLEAN NOT NULL DEFAULT TRUE,
    publicado_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deleted_at DATETIME(6) NULL,
    CONSTRAINT blog_PK PRIMARY KEY (id),
    CONSTRAINT uk_blog_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE blog_imagen (
    id BIGINT AUTO_INCREMENT NOT NULL,
    blog_id BIGINT NOT NULL,
    imagen_id BIGINT NOT NULL,
    tipo VARCHAR(20) NOT NULL DEFAULT 'galeria',
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT blog_imagen_PK PRIMARY KEY (id),
    CONSTRAINT uk_blog_imagen UNIQUE (blog_id, imagen_id),
    CONSTRAINT ck_blog_imagen_tipo CHECK (tipo IN ('principal', 'galeria'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE mensaje_contacto (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    correo VARCHAR(250) NOT NULL,
    comentario VARCHAR(500) NOT NULL,
    -- Fecha de recepción del mensaje.
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT mensaje_contacto_PK PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE catalogo (
    id BIGINT AUTO_INCREMENT NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    slug VARCHAR(250) NOT NULL,
    descripcion VARCHAR(1000) NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT catalogo_PK PRIMARY KEY (id),
    CONSTRAINT uk_catalogo_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE catalogo_bloque (
    id BIGINT AUTO_INCREMENT NOT NULL,
    catalogo_id BIGINT NOT NULL,
    titulo VARCHAR(200) NOT NULL,
    tipo VARCHAR(30) NOT NULL DEFAULT 'grilla',
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT catalogo_bloque_PK PRIMARY KEY (id),
    CONSTRAINT ck_catalogo_bloque_tipo CHECK (tipo IN ('portada', 'grilla', 'lista', 'texto'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE catalogo_bloque_item (
    id BIGINT AUTO_INCREMENT NOT NULL,
    bloque_id BIGINT NOT NULL,
    perfume_id BIGINT NOT NULL,
    orden INT NOT NULL DEFAULT 0,
    CONSTRAINT catalogo_bloque_item_PK PRIMARY KEY (id),
    CONSTRAINT uk_catalogo_bloque_item UNIQUE (bloque_id, perfume_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE catalogo_archivo (
    id BIGINT AUTO_INCREMENT NOT NULL,
    catalogo_id BIGINT NOT NULL,
    ruta VARCHAR(1000) NOT NULL,
    formato VARCHAR(10) NOT NULL,
    -- Cada generación produce un archivo nuevo e inmutable.
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT catalogo_archivo_PK PRIMARY KEY (id),
    CONSTRAINT ck_catalogo_archivo_formato CHECK (formato IN ('pdf', 'html', 'csv'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE configuracion (
    id BIGINT AUTO_INCREMENT NOT NULL,
    clave VARCHAR(100) NOT NULL,
    valor TEXT NOT NULL,
    descripcion VARCHAR(255) NULL,
    CONSTRAINT configuracion_PK PRIMARY KEY (id),
    CONSTRAINT uk_configuracion_clave UNIQUE (clave)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- -----------------------------------------------------
-- Claves foráneas
-- -----------------------------------------------------

ALTER TABLE comuna
    ADD CONSTRAINT comuna_region_FK FOREIGN KEY (region_id)
    REFERENCES region (id) ON DELETE RESTRICT;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_rol_FK FOREIGN KEY (rol_id)
    REFERENCES rol (id) ON DELETE RESTRICT;

ALTER TABLE usuario
    ADD CONSTRAINT usuario_comuna_FK FOREIGN KEY (comuna_id)
    REFERENCES comuna (id) ON DELETE RESTRICT;

ALTER TABLE perfume
    ADD CONSTRAINT perfume_marca_FK FOREIGN KEY (marca_id)
    REFERENCES marca (id) ON DELETE RESTRICT;

ALTER TABLE perfume
    ADD CONSTRAINT perfume_categoria_FK FOREIGN KEY (categoria_id)
    REFERENCES categoria (id) ON DELETE RESTRICT;

ALTER TABLE perfume_etiqueta
    ADD CONSTRAINT perfume_etiqueta_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE CASCADE;

ALTER TABLE perfume_etiqueta
    ADD CONSTRAINT perfume_etiqueta_etiqueta_FK FOREIGN KEY (etiqueta_id)
    REFERENCES etiqueta (id) ON DELETE RESTRICT;

ALTER TABLE perfume_nota
    ADD CONSTRAINT perfume_nota_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE CASCADE;

ALTER TABLE perfume_nota
    ADD CONSTRAINT perfume_nota_nota_FK FOREIGN KEY (nota_id)
    REFERENCES nota (id) ON DELETE RESTRICT;

ALTER TABLE perfume_imagen
    ADD CONSTRAINT perfume_imagen_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE CASCADE;

ALTER TABLE perfume_imagen
    ADD CONSTRAINT perfume_imagen_imagen_FK FOREIGN KEY (imagen_id)
    REFERENCES imagen (id) ON DELETE CASCADE;

ALTER TABLE pedido
    ADD CONSTRAINT pedido_usuario_FK FOREIGN KEY (usuario_id)
    REFERENCES usuario (id) ON DELETE SET NULL;

ALTER TABLE pedido
    ADD CONSTRAINT pedido_comuna_FK FOREIGN KEY (comuna_id)
    REFERENCES comuna (id) ON DELETE RESTRICT;

ALTER TABLE pedido_item
    ADD CONSTRAINT pedido_item_pedido_FK FOREIGN KEY (pedido_id)
    REFERENCES pedido (id) ON DELETE CASCADE;

ALTER TABLE pedido_item
    ADD CONSTRAINT pedido_item_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE RESTRICT;

ALTER TABLE pago
    ADD CONSTRAINT pago_pedido_FK FOREIGN KEY (pedido_id)
    REFERENCES pedido (id) ON DELETE CASCADE;

ALTER TABLE blog
    ADD CONSTRAINT blog_usuario_FK FOREIGN KEY (usuario_id)
    REFERENCES usuario (id) ON DELETE RESTRICT;

ALTER TABLE blog_imagen
    ADD CONSTRAINT blog_imagen_blog_FK FOREIGN KEY (blog_id)
    REFERENCES blog (id) ON DELETE CASCADE;

ALTER TABLE blog_imagen
    ADD CONSTRAINT blog_imagen_imagen_FK FOREIGN KEY (imagen_id)
    REFERENCES imagen (id) ON DELETE CASCADE;

ALTER TABLE catalogo_bloque
    ADD CONSTRAINT catalogo_bloque_catalogo_FK FOREIGN KEY (catalogo_id)
    REFERENCES catalogo (id) ON DELETE CASCADE;

ALTER TABLE catalogo_bloque_item
    ADD CONSTRAINT catalogo_bloque_item_bloque_FK FOREIGN KEY (bloque_id)
    REFERENCES catalogo_bloque (id) ON DELETE CASCADE;

ALTER TABLE catalogo_bloque_item
    ADD CONSTRAINT catalogo_bloque_item_perfume_FK FOREIGN KEY (perfume_id)
    REFERENCES perfume (id) ON DELETE RESTRICT;

ALTER TABLE catalogo_archivo
    ADD CONSTRAINT catalogo_archivo_catalogo_FK FOREIGN KEY (catalogo_id)
    REFERENCES catalogo (id) ON DELETE CASCADE;

-- -----------------------------------------------------
-- Índices de consulta
-- -----------------------------------------------------

CREATE INDEX idx_perfume_categoria ON perfume (categoria_id);
CREATE INDEX idx_perfume_marca ON perfume (marca_id);
CREATE INDEX idx_perfume_activo ON perfume (activo);
CREATE INDEX idx_perfume_etiqueta_etiqueta ON perfume_etiqueta (etiqueta_id);
CREATE INDEX idx_perfume_nota_nota ON perfume_nota (nota_id);
CREATE INDEX idx_pedido_usuario ON pedido (usuario_id);
CREATE INDEX idx_pedido_estado ON pedido (estado);
CREATE INDEX idx_pedido_item_pedido ON pedido_item (pedido_id);
CREATE INDEX idx_pago_pedido ON pago (pedido_id);
CREATE INDEX idx_blog_usuario ON blog (usuario_id);
CREATE INDEX idx_blog_imagen_blog ON blog_imagen (blog_id);
CREATE INDEX idx_blog_imagen_imagen ON blog_imagen (imagen_id);
CREATE INDEX idx_catalogo_bloque_catalogo ON catalogo_bloque (catalogo_id);
CREATE INDEX idx_catalogo_bloque_item_bloque ON catalogo_bloque_item (bloque_id);
CREATE INDEX idx_catalogo_archivo_catalogo ON catalogo_archivo (catalogo_id);
