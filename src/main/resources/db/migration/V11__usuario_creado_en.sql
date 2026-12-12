-- V11: fecha de alta del usuario (UsuarioResponse.creadoEn, tarea 4.10).
-- Los usuarios existentes quedan con la fecha de esta migración (no hay dato histórico).
ALTER TABLE usuario
    ADD COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);
