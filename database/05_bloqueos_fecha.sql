-- D-04: tabla de bloqueos por fecha para reagendar sin cruces simultáneos.
-- Selecciona barberia o barberia_test y ejecuta sobre una base creada antes de D-04.
-- Las bases nuevas ya la reciben con 01_schema.sql.
CREATE TABLE IF NOT EXISTS bloqueos_fecha (
    fecha DATE PRIMARY KEY
) ENGINE = InnoDB;
