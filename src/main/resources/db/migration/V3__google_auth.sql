-- Login con Google: identificador de la cuenta de Google y contraseña opcional.
-- Los usuarios creados solo con Google no tienen contraseña (password_hash NULL).
ALTER TABLE usuario
    MODIFY COLUMN password_hash VARCHAR(255) NULL,
    ADD COLUMN google_id VARCHAR(255) NULL AFTER password_hash,
    ADD CONSTRAINT uk_usuario_google_id UNIQUE (google_id);
