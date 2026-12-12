-- V12: mensajes de contacto para el panel (tarea 4.11).
-- created_at ya existe desde V1. Los mensajes anteriores quedan sin asunto y como no leídos.
ALTER TABLE mensaje_contacto
    ADD COLUMN asunto VARCHAR(150) NULL,
    ADD COLUMN leido BOOLEAN NOT NULL DEFAULT FALSE;
