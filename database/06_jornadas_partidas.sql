-- B-02: jornadas partidas. Aplicar una vez a bases creadas antes de este cambio.
-- Selecciona barberia o barberia_test. En instalaciones nuevas 01_schema.sql ya incluye este cambio.
ALTER TABLE horarios_barberos
  ADD CONSTRAINT uq_horario_bloque UNIQUE (barbero_id, dia_semana, hora_inicio);

ALTER TABLE horarios_barberos DROP INDEX barbero_id;
