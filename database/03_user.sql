-- Barbería Royal | 03: usuario administrador local del proyecto
-- Ejecutar como root de MySQL, después de crear la base.
-- MySQL genera una contraseña aleatoria al crear la cuenta: guardarla de forma privada.
-- Si la cuenta existe, IF NOT EXISTS no cambia su contraseña.
-- No copiar la contraseña en Git ni compartirla con el equipo.
CREATE USER IF NOT EXISTS 'barberia_root'@'localhost' IDENTIFIED BY RANDOM PASSWORD;

-- Permisos administrativos limitados al esquema del proyecto, sin GRANT OPTION.
-- Se escapa el guion bajo para no usarlo como comodín (configuración MySQL por defecto).
GRANT ALL PRIVILEGES ON `barberia\_royal`.* TO 'barberia_root'@'localhost';

SHOW GRANTS FOR 'barberia_root'@'localhost';

-- Solo desarrollo local. Para producción, separar usuario de migraciones y usuario de aplicación.
-- Si olvidaste la contraseña, ejecutar manualmente como root:
-- ALTER USER 'barberia_root'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
