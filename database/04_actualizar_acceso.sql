-- Solo para bases creadas con el esquema de A-02 que tienen contrasena_hash.
-- Los perfiles importados conservan sus cuentas pendientes de aprovisionar.
ALTER TABLE usuarios CHANGE COLUMN contrasena_hash contrasena VARCHAR(128) NULL;

DROP PROCEDURE IF EXISTS crear_acceso_barbero;
DELIMITER $$
CREATE PROCEDURE crear_acceso_barbero(
  IN p_correo VARCHAR(100), IN p_contrasena VARCHAR(128), IN p_barbero_id BIGINT
)
BEGIN
  DECLARE v_nombre VARCHAR(80);
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  SELECT nombre INTO v_nombre FROM barberos WHERE id = p_barbero_id;
  IF v_nombre IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero no existe.';
  END IF;

  -- Los campos UNIQUE impiden repetir el correo o dar dos cuentas al mismo barbero
  START TRANSACTION;
  INSERT INTO usuarios (correo, contrasena) VALUES (LOWER(TRIM(p_correo)), p_contrasena);
  INSERT INTO perfiles (id, nombre, rol, barbero_id)
  VALUES (LAST_INSERT_ID(), v_nombre, 'barbero', p_barbero_id);
  COMMIT;
END$$

DELIMITER ;
