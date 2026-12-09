-- Barbería Royal | 03: usuario administrador local del proyecto
-- Ejecutar como root de MySQL, después de crear la base.
-- MySQL genera una contraseña aleatoria al crear la cuenta: guardarla de forma privada.
-- Si la cuenta existe, IF NOT EXISTS no cambia su contraseña.
-- No copiar la contraseña en Git ni compartirla con el equipo.
CREATE USER IF NOT EXISTS 'barberia'@'localhost' IDENTIFIED BY RANDOM PASSWORD;

-- Permisos administrativos limitados al esquema del proyecto, sin GRANT OPTION.
GRANT ALL PRIVILEGES ON `barberia`.* TO 'barberia'@'localhost';

SHOW GRANTS FOR 'barberia'@'localhost';

-- Solo desarrollo local. Para producción, separar usuario de migraciones y usuario de aplicación.
-- Si olvidaste la contraseña, ejecutar manualmente como root:
-- ALTER USER 'barberia'@'localhost' IDENTIFIED BY RANDOM PASSWORD;

-- Cuenta separada para las pruebas. Ejecuta después de crear barberia_test.
CREATE USER IF NOT EXISTS 'barberia_test'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT ALL PRIVILEGES ON `barberia\_test`.* TO 'barberia_test'@'localhost';
