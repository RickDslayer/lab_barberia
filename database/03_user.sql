-- Barbería Royal | 03: usuario administrador local del proyecto
-- Ejecutar como root de MySQL, después de crear la base.
-- MySQL genera una contraseña aleatoria al crear la cuenta: guardarla de forma privada.
-- Si la cuenta existe, IF NOT EXISTS no cambia su contraseña.
-- No copiar la contraseña en Git ni compartirla con el equipo.
CREATE USER IF NOT EXISTS 'barberia'@'localhost' IDENTIFIED BY "Barberia_123";

-- Permisos administrativos limitados al esquema del proyecto, sin GRANT OPTION.
GRANT ALL PRIVILEGES ON `barberia`.* TO 'barberia'@'localhost';

SHOW GRANTS FOR 'barberia'@'localhost';
