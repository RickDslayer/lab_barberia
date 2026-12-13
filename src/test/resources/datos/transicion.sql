-- A-06: juego sintético para verificar la transición a Spring Boot y MySQL local.
-- Dos barberos con cuenta, los cuatro estados de cita, una cita multiservicio, otra sin filas de detalle,
-- observaciones y fechas de recordatorio nulas y pobladas. Los precios cobrados (cita_servicios)
-- difieren a propósito del precio actual del catálogo.
INSERT INTO servicios (id, nombre, precio, duracion_minutos, descripcion, icono) VALUES
  (96001, 'Corte transición', 22000, 45, 'Servicio sintético A-06', 'scissors'),
  (96002, 'Barba transición', 16000, 30, NULL, 'razor');

INSERT INTO barberos (id, nombre) VALUES (96001, 'Barbero Uno'), (96002, 'Barbero Dos');

INSERT INTO horarios_barberos (barbero_id, dia_semana, hora_inicio, hora_fin) VALUES
  (96001, 1, '07:00', '19:00'), (96001, 2, '07:00', '19:00'), (96001, 3, '07:00', '19:00'),
  (96002, 1, '07:00', '19:00'), (96002, 2, '07:00', '19:00'), (96002, 3, '07:00', '19:00');

INSERT INTO usuarios (id, correo, contrasena, ultimo_ingreso) VALUES
  (96001, 'uno.transicion@example.test', 'clave-transicion', NULL),
  (96002, 'dos.transicion@example.test', 'clave-transicion', '2029-12-30 14:00:00'),
  (96003, 'admin.transicion@example.test', 'clave-transicion', NULL);

INSERT INTO perfiles (id, nombre, rol, barbero_id) VALUES
  (96001, 'Barbero Uno', 'barbero', 96001),
  (96002, 'Barbero Dos', 'barbero', 96002),
  (96003, 'Admin Transición', 'admin', NULL);

INSERT INTO clientes (id, nombre, correo) VALUES
  (96001, 'Cliente Multiservicio', 'multi.transicion@example.test'),
  (96002, 'Cliente Sin Detalle', 'sin.detalle@example.test');

-- 2030-01-07 es lunes (dia_semana = 1).
INSERT INTO citas (id, fecha, hora_inicio, hora_fin, estado, observaciones, servicio_id, cliente_id, barbero_id,
                   creado_en, recordatorio_enviado_en, recordatorio_bloqueado_en) VALUES
  (96001, '2030-01-07', '09:00', '10:15', 'pendiente', 'Prefiere tijera; llega 5 minutos antes.',
   96001, 96001, 96001, '2025-12-01 10:00:00.123456', '2030-01-06 15:00:00.000001', NULL),
  (96002, '2030-01-07', '11:00', '11:45', 'confirmada', NULL,
   96001, 96002, 96001, '2025-12-02 08:30:00.654321', NULL, '2030-01-06 16:00:00.5'),
  (96003, '2030-01-08', '09:00', '09:30', 'completada', 'Atendida sin novedad.',
   96002, 96001, 96002, '2025-12-03 12:00:00', '2030-01-07 15:00:00', '2030-01-07 15:00:00'),
  (96004, '2030-01-08', '10:00', '10:45', 'cancelada', NULL,
   96001, 96002, 96002, '2025-12-04 09:15:00', NULL, NULL);

-- 96001: multiservicio con precios históricos; 96002: sin filas de detalle (cita importada).
INSERT INTO cita_servicios (cita_id, servicio_id, orden, precio, duracion_minutos) VALUES
  (96001, 96001, 1, 20000.50, 45),
  (96001, 96002, 2, 15000, 30),
  (96003, 96002, 1, 15000, 30),
  (96004, 96001, 1, 20000, 45);
