INSERT INTO servicios (nombre, precio, duracion_minutos, activo, icono)
VALUES ('Corte de catálogo', 18000.25, 30, TRUE, 'comb'),
       ('Barba de catálogo', 24000.50, 45, TRUE, NULL),
       ('Servicio retirado de catálogo', 12000.00, 30, FALSE, 'razor');

INSERT INTO barberos (nombre) VALUES ('Barbero de catálogo uno');
SET @barbero_uno = LAST_INSERT_ID();
INSERT INTO barberos (nombre) VALUES ('Barbero de catálogo dos');
SET @barbero_dos = LAST_INSERT_ID();

INSERT INTO horarios_barberos (barbero_id, dia_semana, hora_inicio, hora_fin)
VALUES (@barbero_uno, 1, '08:00:00', '17:00:00'),
       (@barbero_dos, 1, '09:00:00', '18:00:00');

INSERT INTO vacaciones_barberos (barbero_id, fecha_inicio, fecha_fin, estado)
VALUES (@barbero_uno, '2030-01-14', '2030-01-20', 'aprobado'),
       (@barbero_dos, '2030-01-21', '2030-01-27', 'aprobado');

INSERT INTO clientes (nombre, correo) VALUES ('Cliente de catálogo', 'catalogo@example.com');
SET @cliente_catalogo = LAST_INSERT_ID();
SET @corte_catalogo = (SELECT id FROM servicios WHERE nombre = 'Corte de catálogo');
SET @barba_catalogo = (SELECT id FROM servicios WHERE nombre = 'Barba de catálogo');

INSERT INTO citas (fecha, hora_inicio, hora_fin, servicio_id, cliente_id, barbero_id)
VALUES ('2030-01-07', '09:00:00', '09:30:00', @corte_catalogo, @cliente_catalogo, @barbero_uno);
INSERT INTO cita_servicios (cita_id, servicio_id, precio, duracion_minutos)
VALUES (LAST_INSERT_ID(), @corte_catalogo, 18000.25, 30);

INSERT INTO citas (fecha, hora_inicio, hora_fin, servicio_id, cliente_id, barbero_id)
VALUES ('2030-01-07', '10:00:00', '10:45:00', @barba_catalogo, @cliente_catalogo, @barbero_dos);
INSERT INTO cita_servicios (cita_id, servicio_id, precio, duracion_minutos)
VALUES (LAST_INSERT_ID(), @barba_catalogo, 24000.50, 45);
