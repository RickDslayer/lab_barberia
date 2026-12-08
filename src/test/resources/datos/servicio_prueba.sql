INSERT INTO servicios (nombre, precio, duracion_minutos)
SELECT 'Corte de prueba', 15000.0000, 30
WHERE NOT EXISTS (SELECT 1 FROM servicios WHERE nombre = 'Corte de prueba');
