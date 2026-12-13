-- #14/#15. Aplicar con escrituras detenidas, respaldo y base correcta seleccionada.
-- No elimina filas. Cada ALTER InnoDB es atómico, pero los tres ALTER no forman una transacción.
-- Identifica el nombre real de la FK, usa un nombre nuevo y conserva ON UPDATE.
DELIMITER $$
DROP PROCEDURE IF EXISTS proteger_fk_barbero$$
CREATE PROCEDURE proteger_fk_barbero(IN tabla VARCHAR(64))
BEGIN
  DECLARE cantidad INT;
  DECLARE fk VARCHAR(64);
  DECLARE fk_nueva VARCHAR(64);
  DECLARE regla_borrado VARCHAR(20);
  DECLARE regla_actualizacion VARCHAR(20);
  SELECT COUNT(*), MIN(k.CONSTRAINT_NAME), MIN(r.DELETE_RULE), MIN(r.UPDATE_RULE)
    INTO cantidad, fk, regla_borrado, regla_actualizacion
  FROM information_schema.KEY_COLUMN_USAGE k
  JOIN information_schema.REFERENTIAL_CONSTRAINTS r
    ON r.CONSTRAINT_SCHEMA=k.CONSTRAINT_SCHEMA AND r.CONSTRAINT_NAME=k.CONSTRAINT_NAME
      AND r.TABLE_NAME=k.TABLE_NAME
  WHERE k.TABLE_SCHEMA=DATABASE() AND k.TABLE_NAME=tabla AND k.COLUMN_NAME='barbero_id'
    AND k.REFERENCED_TABLE_SCHEMA=DATABASE() AND k.REFERENCED_TABLE_NAME='barberos'
    AND k.REFERENCED_COLUMN_NAME='id';
  IF cantidad <> 1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='No se encontró una FK inequívoca a barberos; revisar esquema.';
  END IF;
  IF regla_borrado NOT IN ('RESTRICT','NO ACTION') THEN
    SET fk_nueva = CONCAT('fk_c03_', tabla, '_barbero');
    IF fk_nueva = fk THEN SET fk_nueva = CONCAT(fk_nueva, '_v2'); END IF;
    SET @ddl = CONCAT('ALTER TABLE `', REPLACE(tabla,'`','``'), '` DROP FOREIGN KEY `',
      REPLACE(fk,'`','``'), '`, ADD CONSTRAINT `', REPLACE(fk_nueva,'`','``'),
      '` FOREIGN KEY (barbero_id) REFERENCES barberos(id) ON DELETE RESTRICT ON UPDATE ', regla_actualizacion);
    PREPARE instruccion FROM @ddl;
    EXECUTE instruccion;
    DEALLOCATE PREPARE instruccion;
  END IF;
END$$
DELIMITER ;
CALL proteger_fk_barbero('perfiles');
CALL proteger_fk_barbero('horarios_barberos');
CALL proteger_fk_barbero('vacaciones_barberos');
DROP PROCEDURE proteger_fk_barbero;
SELECT TABLE_NAME, CONSTRAINT_NAME, DELETE_RULE, UPDATE_RULE
FROM information_schema.REFERENTIAL_CONSTRAINTS
WHERE CONSTRAINT_SCHEMA=DATABASE() AND REFERENCED_TABLE_NAME='barberos';
