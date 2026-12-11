-- Aplicar una vez al esquema anterior. En instalaciones nuevas 01_schema.sql ya incluye este cambio.
USE barberia_royal;

ALTER TABLE horarios_barberos
  ADD CONSTRAINT uq_horario_bloque UNIQUE (barbero_id, dia_semana, hora_inicio);

ALTER TABLE horarios_barberos DROP INDEX barbero_id;
