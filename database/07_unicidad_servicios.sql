-- #13: ejecutar UNA VEZ sobre instalaciones anteriores, con respaldo y sin escrituras concurrentes.
-- Seleccionar la base correcta antes de ejecutar. En bases nuevas, 01_schema.sql ya incluye este cambio.
-- Auditoria no destructiva: revisar los resultados, resolver colisiones con el equipo; no renombrar ni borrar.
SELECT TRIM(REGEXP_REPLACE(CONVERT(nombre USING utf8mb4), '[[:space:]]+', ' ')) COLLATE utf8mb4_0900_ai_ci AS clave,
       COUNT(*) AS cantidad, GROUP_CONCAT(id ORDER BY id) AS ids
FROM servicios GROUP BY clave HAVING COUNT(*) > 1;
SELECT id, nombre FROM servicios
WHERE CHAR_LENGTH(TRIM(REGEXP_REPLACE(CONVERT(nombre USING utf8mb4), '[[:space:]]+', ' '))) NOT BETWEEN 3 AND 60;
-- Si alguna consulta devuelve filas, detenerse. Incluso si se ejecuta por error, el ALTER es atomico
-- en InnoDB y las restricciones rechazan colisiones/longitudes invalidas sin cambiar nombres ni precios.
ALTER TABLE servicios
  ADD COLUMN nombre_normalizado VARCHAR(60) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
    GENERATED ALWAYS AS (TRIM(REGEXP_REPLACE(CONVERT(nombre USING utf8mb4), '[[:space:]]+', ' '))) STORED,
  ADD CONSTRAINT uq_servicios_nombre_normalizado UNIQUE (nombre_normalizado),
  ADD CONSTRAINT chk_servicios_nombre_normalizado CHECK (CHAR_LENGTH(nombre_normalizado) BETWEEN 3 AND 60);
