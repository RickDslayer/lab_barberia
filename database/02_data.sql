-- Barbería Royal | 02: datos iniciales originales
-- Ejecutar contra la base de desarrollo después de aplicar Flyway, en una base local de desarrollo.
-- Conserva los precios e IDs originales sin convertir unidades monetarias.
-- INSERT IGNORE evita duplicados por las claves existentes; no reconcilia cambios locales.
SET NAMES utf8mb4;

/* =============================================================
   5. DATOS INICIALES
   INSERT IGNORE: si ya existen, no se repiten.
   ============================================================= */
INSERT IGNORE INTO servicios (id, nombre, precio, duracion_minutos, descripcion, icono) VALUES
  (1, 'Corte clásico',     20, 45, 'Corte a tijera y máquina con acabado clásico.', 'scissors'),
  (2, 'Afeitado a navaja', 15, 30, 'Afeitado con toalla caliente y bálsamo.',       'razor'),
  (3, 'Barba y perfilado', 18, 30, 'Recorte, perfilado y cuidado de barba.',        'mustache'),
  (4, 'Corte + Barba',     32, 75, 'Corte clásico más barba y perfilado.',          'pole'),
  (5, 'Limpieza facial',   25, 40, 'Limpieza profunda y mascarilla.',               'face'),
  (6, 'Experiencia Royal', 45, 90, 'Corte, barba, facial y bebida de cortesía.',    'crown');

-- Un barbero con horario de lunes a sábado, para poder probar
INSERT IGNORE INTO barberos (id, nombre) VALUES (1, 'Santiago López');

INSERT IGNORE INTO horarios_barberos (barbero_id, dia_semana, hora_inicio, hora_fin) VALUES
  (1, 1, '07:00', '19:00'),
  (1, 2, '07:00', '19:00'),
  (1, 3, '07:00', '19:00'),
  (1, 4, '07:00', '19:00'),
  (1, 5, '07:00', '19:00'),
  (1, 6, '07:00', '19:00');
