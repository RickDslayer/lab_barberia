-- Barbería Royal | 01: esquema completo para MySQL 8.4
-- Ejecuta el archivo completo (en Workbench, el rayo «Execute»); crea y selecciona la base barberia.
-- Para la base de pruebas, cambia barberia por barberia_test en las dos líneas de CREATE DATABASE y USE.
-- Incluye todos los cambios de las tareas (A-02 … C-06); no hay scripts de actualización aparte.
-- Si la base ya tiene tablas (por ejemplo, de una versión anterior), el script se detiene sin tocar nada:
-- respáldala si necesitas sus datos, ejecuta DROP DATABASE barberia; y vuelve a ejecutar este archivo.
SET NAMES utf8mb4;
SET SESSION default_storage_engine = InnoDB;

CREATE DATABASE IF NOT EXISTS barberia CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE barberia;

-- Comprobación previa: el esquema solo se crea sobre una base vacía.
DROP PROCEDURE IF EXISTS comprobar_base_vacia;
DELIMITER $$
CREATE PROCEDURE comprobar_base_vacia()
BEGIN
  IF EXISTS (SELECT 1 FROM information_schema.tables
             WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT =
      'La base ya tiene tablas: respáldala si hace falta, bórrala con DROP DATABASE y vuelve a ejecutar 01_schema.sql.';
  END IF;
END$$
DELIMITER ;
CALL comprobar_base_vacia();
DROP PROCEDURE comprobar_base_vacia;

/* =============================================================
   1. TABLAS
   ============================================================= */
CREATE TABLE servicios (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(60) NOT NULL,
    nombre_normalizado VARCHAR(60) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci
      GENERATED ALWAYS AS (TRIM(REGEXP_REPLACE(CONVERT(nombre USING utf8mb4), '[[:space:]]+', ' '))) STORED,
    descripcion TEXT,
    precio DECIMAL(30,12) NOT NULL,
    duracion_minutos INT NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    icono VARCHAR(20),
    CONSTRAINT uq_servicios_nombre UNIQUE (nombre),
    CONSTRAINT uq_servicios_nombre_normalizado UNIQUE (nombre_normalizado),
    CONSTRAINT chk_servicios_nombre_normalizado CHECK (CHAR_LENGTH(nombre_normalizado) BETWEEN 3 AND 60),
    CHECK (CHAR_LENGTH(TRIM(nombre)) BETWEEN 3 AND 60),
    CHECK (precio >= 0 AND precio <= 10000000),
    CHECK (duracion_minutos BETWEEN 5 AND 240),
    CHECK (icono IS NULL OR REGEXP_LIKE(icono, '^[a-z]{2,20}$', 'c'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS barberos (
  id      BIGINT       AUTO_INCREMENT PRIMARY KEY,
  nombre  VARCHAR(80)  NOT NULL,
  activo  BOOLEAN      NOT NULL DEFAULT TRUE,
  telefono   TEXT,
  creado_en  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

-- correo_normalizado (UNIQUE) evita crear dos clientes con el mismo correo.
CREATE TABLE IF NOT EXISTS clientes (
  id      BIGINT        AUTO_INCREMENT PRIMARY KEY,
  nombre  VARCHAR(80)   NOT NULL,
  correo  VARCHAR(100)  NOT NULL,
  email      TEXT,
  creado_en  TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  correo_normalizado VARCHAR(100) GENERATED ALWAYS AS (LOWER(TRIM(correo))) STORED UNIQUE,
  INDEX (correo)
);

-- Reemplaza a auth.users de Supabase.
-- Credenciales en texto plano para el ejercicio local.
-- correo y contrasena admiten NULL: los perfiles importados quedan pendientes de aprovisionar.
CREATE TABLE IF NOT EXISTS usuarios (
  id               BIGINT        AUTO_INCREMENT PRIMARY KEY,
  correo           VARCHAR(100)  NULL UNIQUE,
  contrasena       VARCHAR(128)  NULL,
  ultimo_ingreso   DATETIME
);

CREATE TABLE IF NOT EXISTS perfiles (
  id          BIGINT       PRIMARY KEY,               -- el mismo id del usuario
  nombre      VARCHAR(80)  NOT NULL,
  rol         ENUM('admin', 'barbero') NOT NULL,
  barbero_id  BIGINT       UNIQUE,                    -- vacío para el admin
  uuid_origen CHAR(36)     UNIQUE,                    -- id de Supabase al importar
  creado_en   TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  FOREIGN KEY (id)         REFERENCES usuarios(id) ON DELETE CASCADE,
  FOREIGN KEY (barbero_id) REFERENCES barberos(id) ON DELETE RESTRICT
);

-- dia_semana: 0 = domingo, 1 = lunes ... 6 = sábado
CREATE TABLE IF NOT EXISTS horarios_barberos (
  id           BIGINT    AUTO_INCREMENT PRIMARY KEY,
  barbero_id   BIGINT    NOT NULL,
  dia_semana   SMALLINT  NOT NULL,
  hora_inicio  TIME      NOT NULL,
  hora_fin     TIME      NOT NULL,
  activo       BOOLEAN   NOT NULL DEFAULT TRUE,
  CONSTRAINT uq_horario_bloque UNIQUE (barbero_id, dia_semana, hora_inicio),
  FOREIGN KEY (barbero_id) REFERENCES barberos(id) ON DELETE RESTRICT,
  CHECK (dia_semana BETWEEN 0 AND 6),
  CHECK (hora_inicio < hora_fin)
);

CREATE TABLE IF NOT EXISTS vacaciones_barberos (
  id            BIGINT  AUTO_INCREMENT PRIMARY KEY,
  barbero_id    BIGINT  NOT NULL,
  fecha_inicio  DATE    NOT NULL,
  fecha_fin     DATE    NOT NULL,
  motivo        VARCHAR(120),
  estado        ENUM('pendiente', 'aprobado', 'rechazado') NOT NULL DEFAULT 'pendiente',
  creado_en     TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  FOREIGN KEY (barbero_id) REFERENCES barberos(id) ON DELETE RESTRICT,
  CHECK (fecha_fin >= fecha_inicio)
);

CREATE TABLE IF NOT EXISTS citas (
  id             BIGINT       AUTO_INCREMENT PRIMARY KEY,
  fecha          DATE         NOT NULL,
  hora_inicio    TIME         NOT NULL,
  hora_fin       TIME         NOT NULL,
  estado         VARCHAR(20)  NOT NULL DEFAULT 'pendiente',
  observaciones  TEXT,
  servicio_id    BIGINT       NOT NULL,               -- primer servicio de la cita
  cliente_id     BIGINT       NOT NULL,
  barbero_id     BIGINT       NOT NULL,
  creado_en      TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  recordatorio_enviado_en    TIMESTAMP(6) NULL,
  recordatorio_bloqueado_en  TIMESTAMP(6) NULL,
  INDEX (barbero_id, fecha),
  FOREIGN KEY (servicio_id) REFERENCES servicios(id),
  FOREIGN KEY (cliente_id)  REFERENCES clientes(id),
  FOREIGN KEY (barbero_id)  REFERENCES barberos(id),
  CHECK (estado IN ('pendiente','confirmada','completada','cancelada')),
  CHECK (hora_inicio < hora_fin)
);

-- Una cita puede tener varios servicios.
-- Se copia el precio y la duración para conservar lo que se cobró.
CREATE TABLE IF NOT EXISTS cita_servicios (
  cita_id           BIGINT         NOT NULL,
  servicio_id       BIGINT         NOT NULL,
  orden             SMALLINT       NOT NULL DEFAULT 1,
  precio            DECIMAL(30,12) NOT NULL DEFAULT 0,
  duracion_minutos  INT            NOT NULL,
  PRIMARY KEY (cita_id, servicio_id),
  FOREIGN KEY (cita_id)     REFERENCES citas(id) ON DELETE CASCADE,
  FOREIGN KEY (servicio_id) REFERENCES servicios(id),
  CHECK (precio >= 0),
  CHECK (duracion_minutos > 0)
);

-- D-04: una fila por fecha para serializar reagendamientos con SELECT ... FOR UPDATE.
CREATE TABLE IF NOT EXISTS bloqueos_fecha (
  fecha DATE PRIMARY KEY
) ENGINE=InnoDB;

/* =============================================================
   2. REGLAS PARA LAS CITAS (TRIGGERS)
   DELIMITER cambia el "fin de instrucción" a $$ para poder
   escribir bloques que tienen varios ; por dentro.
   ============================================================= */
DELIMITER $$

-- Un barbero no puede tener dos citas que se crucen
DROP PROCEDURE IF EXISTS validar_cruce_citas$$
CREATE PROCEDURE validar_cruce_citas(
  IN p_cita_id BIGINT, IN p_barbero_id BIGINT, IN p_fecha DATE, IN p_inicio TIME, IN p_fin TIME
)
BEGIN
  IF p_fin <= p_inicio THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La cita debe terminar después de la hora de inicio.';
  END IF;

  IF EXISTS (
    SELECT 1 FROM citas
    WHERE id <> p_cita_id AND barbero_id = p_barbero_id AND fecha = p_fecha
      AND estado <> 'cancelada'
      AND hora_inicio < p_fin AND p_inicio < hora_fin
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero ya tiene una cita en ese horario. Elige otra hora.';
  END IF;
END$$

-- Al crear una cita: horario del barbero, vacaciones y cruces
DROP TRIGGER IF EXISTS citas_antes_de_insertar$$
CREATE TRIGGER citas_antes_de_insertar BEFORE INSERT ON citas
FOR EACH ROW
BEGIN
  IF NEW.estado <> 'cancelada' THEN
    -- DAYOFWEEK da 1 = domingo, por eso se resta 1
    IF NOT EXISTS (
      SELECT 1 FROM horarios_barberos h
      WHERE h.barbero_id = NEW.barbero_id AND h.activo
        AND h.dia_semana = DAYOFWEEK(NEW.fecha) - 1
        AND h.hora_inicio <= NEW.hora_inicio AND NEW.hora_fin <= h.hora_fin
    ) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero no atiende a esa hora. Elige otra.';
    END IF;

    IF EXISTS (
      SELECT 1 FROM vacaciones_barberos v
      WHERE v.barbero_id = NEW.barbero_id AND v.estado = 'aprobado'
        AND NEW.fecha BETWEEN v.fecha_inicio AND v.fecha_fin
    ) THEN
      SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero está de vacaciones ese día. Elige otro.';
    END IF;

    CALL validar_cruce_citas(0, NEW.barbero_id, NEW.fecha, NEW.hora_inicio, NEW.hora_fin);
  END IF;
END$$

-- Al reagendar (o reactivar una cancelada): revisar cruces
DROP TRIGGER IF EXISTS citas_antes_de_actualizar$$
CREATE TRIGGER citas_antes_de_actualizar BEFORE UPDATE ON citas
FOR EACH ROW
BEGIN
  IF NEW.estado <> 'cancelada' AND (
       OLD.estado = 'cancelada'
    OR NEW.fecha <> OLD.fecha
    OR NEW.hora_inicio <> OLD.hora_inicio
    OR NEW.hora_fin <> OLD.hora_fin
    OR NEW.barbero_id <> OLD.barbero_id
  ) THEN
    CALL validar_cruce_citas(OLD.id, NEW.barbero_id, NEW.fecha, NEW.hora_inicio, NEW.hora_fin);
  END IF;
END$$


/* =============================================================
   3. PROCEDIMIENTOS
   ============================================================= */

-- Reservar una cita. p_servicios es una lista JSON de ids, por ejemplo '[1,3]'
DROP PROCEDURE IF EXISTS agendar_cita$$
CREATE PROCEDURE agendar_cita(
  IN p_nombre VARCHAR(200), IN p_email VARCHAR(200), IN p_servicios JSON,
  IN p_fecha DATE, IN p_hora TIME, IN p_barbero_id BIGINT
)
BEGIN
  DECLARE v_ahora    DATETIME;
  DECLARE v_pedidos  INT;
  DECLARE v_validos  INT;
  DECLARE v_total    INT;       -- minutos que suman los servicios
  DECLARE v_primero  BIGINT;
  DECLARE v_barbero  BIGINT;
  DECLARE v_cliente  BIGINT;
  DECLARE v_cita     BIGINT;
  DECLARE v_fin      TIME;

  -- Si algo falla, se deshace todo y se muestra el error
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  -- Hora actual de Colombia (UTC-5)
  SET v_ahora  = CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00');
  SET p_nombre = REGEXP_REPLACE(TRIM(COALESCE(p_nombre, '')), '[[:space:]]+', ' ');
  SET p_email  = LOWER(TRIM(COALESCE(p_email, '')));

  IF CHAR_LENGTH(p_nombre) < 5 OR CHAR_LENGTH(p_nombre) > 80 OR LOCATE(' ', p_nombre) = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Escribe tu nombre completo.';
  END IF;
  IF CHAR_LENGTH(p_email) > 100 OR NOT REGEXP_LIKE(p_email, '^[^[:space:]@]+@[^[:space:]@]+\\.[^[:space:]@]{2,}$') THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El correo no es válido.';
  END IF;

  -- JSON_TABLE convierte la lista '[1,3]' en filas
  SELECT COUNT(DISTINCT j.servicio_id) INTO v_pedidos
  FROM JSON_TABLE(p_servicios, '$[*]' COLUMNS (servicio_id BIGINT PATH '$')) AS j;

  IF v_pedidos = 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Elige al menos un servicio.';
  END IF;
  IF v_pedidos > 6 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Puedes elegir hasta 6 servicios por cita.';
  END IF;

  SELECT COUNT(*), COALESCE(SUM(s.duracion_minutos), 0) INTO v_validos, v_total
  FROM servicios s
  WHERE s.activo AND s.id IN (
    SELECT j.servicio_id FROM JSON_TABLE(p_servicios, '$[*]' COLUMNS (servicio_id BIGINT PATH '$')) AS j
  );

  IF v_validos <> v_pedidos THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Algún servicio ya no está disponible. Recarga la página.';
  END IF;

  IF p_fecha IS NULL OR p_fecha < DATE(v_ahora) OR p_fecha > DATE(v_ahora) + INTERVAL 100 DAY THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La fecha no es válida.';
  END IF;
  IF DAYOFWEEK(p_fecha) = 1 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Los domingos no atendemos.';
  END IF;
  IF p_hora IS NULL OR p_hora < '00:00:00' OR p_hora >= '24:00:00'
     OR MINUTE(p_hora) NOT IN (0, 30) OR SECOND(p_hora) <> 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La hora no es válida.';
  END IF;
  IF TIMESTAMP(p_fecha, p_hora) <= v_ahora THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Esa hora ya pasó. Elige otra.';
  END IF;
  IF TIME_TO_SEC(p_hora) / 60 + v_total > 24 * 60 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Los servicios terminan después de medianoche. Elige una hora más temprana.';
  END IF;
  SET v_fin = ADDTIME(p_hora, SEC_TO_TIME(v_total * 60));

  START TRANSACTION;

  -- FOR UPDATE bloquea al barbero: dos reservas al mismo tiempo se atienden una por una
  SELECT id INTO v_barbero FROM barberos WHERE id = p_barbero_id AND activo FOR UPDATE;
  IF v_barbero IS NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero no está disponible.';
  END IF;

  SELECT id INTO v_cliente FROM clientes WHERE correo = p_email ORDER BY id LIMIT 1;
  IF v_cliente IS NULL THEN
    INSERT INTO clientes (nombre, correo) VALUES (p_nombre, p_email);
    SET v_cliente = LAST_INSERT_ID();
  END IF;

  SELECT j.servicio_id INTO v_primero
  FROM JSON_TABLE(p_servicios, '$[*]' COLUMNS (orden FOR ORDINALITY, servicio_id BIGINT PATH '$')) AS j
  WHERE j.servicio_id IS NOT NULL
  ORDER BY j.orden LIMIT 1;

  -- Aquí actúa el trigger: horario, vacaciones y cruces
  INSERT INTO citas (fecha, hora_inicio, hora_fin, servicio_id, cliente_id, barbero_id)
  VALUES (p_fecha, p_hora, v_fin, v_primero, v_cliente, p_barbero_id);
  SET v_cita = LAST_INSERT_ID();

  INSERT INTO cita_servicios (cita_id, servicio_id, orden, precio, duracion_minutos)
  SELECT v_cita, s.id, MIN(j.orden), s.precio, s.duracion_minutos
  FROM JSON_TABLE(p_servicios, '$[*]' COLUMNS (orden FOR ORDINALITY, servicio_id BIGINT PATH '$')) AS j
  JOIN servicios s ON s.id = j.servicio_id
  GROUP BY s.id, s.precio, s.duracion_minutos;

  COMMIT;
  SELECT v_cita AS cita_id;
END$$

-- Reemplaza el horario completo de un barbero.
-- Ejemplo de p_horario: '[{"dia_semana":1,"hora_inicio":"09:00","hora_fin":"18:00","activo":true}]'
DROP PROCEDURE IF EXISTS guardar_horario_barbero$$
CREATE PROCEDURE guardar_horario_barbero(IN p_barbero_id BIGINT, IN p_horario JSON)
BEGIN
  DECLARE v_malos INT;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION
  BEGIN
    ROLLBACK;
    RESIGNAL;
  END;

  IF NOT EXISTS (SELECT 1 FROM barberos WHERE id = p_barbero_id) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El barbero no existe.';
  END IF;
  IF p_horario IS NULL OR JSON_TYPE(p_horario) <> 'ARRAY' THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El horario no es válido.';
  END IF;

  SELECT COUNT(*) INTO v_malos
  FROM JSON_TABLE(p_horario, '$[*]' COLUMNS (
         dia_semana  INT  PATH '$.dia_semana',
         hora_inicio TIME PATH '$.hora_inicio',
         hora_fin    TIME PATH '$.hora_fin'
       )) AS d
  WHERE d.dia_semana IS NULL OR d.dia_semana NOT BETWEEN 1 AND 6
     OR d.hora_inicio IS NULL OR d.hora_fin IS NULL
     OR d.hora_inicio >= d.hora_fin OR d.hora_fin > '24:00:00'
     OR MINUTE(d.hora_inicio) NOT IN (0, 30) OR MINUTE(d.hora_fin) NOT IN (0, 30);

  IF v_malos > 0 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El horario no es válido (lunes a sábado; la salida va después de la entrada).';
  END IF;

  START TRANSACTION;
  DELETE FROM horarios_barberos WHERE barbero_id = p_barbero_id;
  INSERT INTO horarios_barberos (barbero_id, dia_semana, hora_inicio, hora_fin, activo)
  SELECT p_barbero_id, d.dia_semana, d.hora_inicio, d.hora_fin,
         COALESCE(d.activo, 'true') IN ('true', '1')
  FROM JSON_TABLE(p_horario, '$[*]' COLUMNS (
         dia_semana  INT        PATH '$.dia_semana',
         hora_inicio TIME       PATH '$.hora_inicio',
         hora_fin    TIME       PATH '$.hora_fin',
         activo      VARCHAR(5) PATH '$.activo'
       )) AS d;
  COMMIT;
END$$

-- Un barbero pide vacaciones (quedan 'pendiente' hasta que el admin responda)
DROP PROCEDURE IF EXISTS solicitar_vacaciones$$
CREATE PROCEDURE solicitar_vacaciones(
  IN p_barbero_id BIGINT, IN p_inicio DATE, IN p_fin DATE, IN p_motivo VARCHAR(500)
)
BEGIN
  DECLARE v_hoy DATE;
  SET v_hoy    = DATE(CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00'));
  SET p_motivo = NULLIF(REGEXP_REPLACE(TRIM(COALESCE(p_motivo, '')), '[[:space:]]+', ' '), '');

  IF CHAR_LENGTH(p_motivo) > 120 THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El motivo no puede pasar de 120 caracteres.';
  END IF;
  IF p_inicio IS NULL OR p_fin IS NULL OR p_inicio < v_hoy OR p_inicio > v_hoy + INTERVAL 365 DAY THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La fecha de inicio no es válida.';
  END IF;
  IF p_fin < p_inicio THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'La fecha final debe ser igual o posterior a la de inicio.';
  END IF;
  IF p_fin > p_inicio + INTERVAL 60 DAY THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Una solicitud no puede pasar de 60 días.';
  END IF;
  IF EXISTS (
    SELECT 1 FROM vacaciones_barberos
    WHERE barbero_id = p_barbero_id AND estado IN ('pendiente', 'aprobado')
      AND fecha_inicio <= p_fin AND p_inicio <= fecha_fin
  ) THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Ya tienes vacaciones pedidas o aprobadas en esas fechas.';
  END IF;

  INSERT INTO vacaciones_barberos (barbero_id, fecha_inicio, fecha_fin, motivo)
  VALUES (p_barbero_id, p_inicio, p_fin, p_motivo);
  SELECT LAST_INSERT_ID() AS solicitud_id;
END$$

-- Crea la cuenta de acceso de un barbero para el ejercicio local.
-- p_contrasena se guarda tal cual: pasa un hash BCrypt. Si pasas texto plano, la aplicación
-- lo cifra al arrancar (MigracionClaves). Lo normal es crear las cuentas desde el panel.
DROP PROCEDURE IF EXISTS crear_acceso_barbero$$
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


/* =============================================================
   4. VISTAS
   ============================================================= */

-- Para la página de reservas: qué horas están ocupadas
CREATE OR REPLACE VIEW vista_horas_ocupadas AS
SELECT fecha, hora_inicio, hora_fin, barbero_id
FROM citas
WHERE estado <> 'cancelada'
  AND fecha >= DATE(CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00')) - INTERVAL 1 DAY;

-- Para la página de reservas: horarios de los barberos activos
CREATE OR REPLACE VIEW vista_horarios_publicos AS
SELECT h.barbero_id, h.dia_semana, h.hora_inicio, h.hora_fin
FROM horarios_barberos h
JOIN barberos b ON b.id = h.barbero_id
WHERE h.activo AND b.activo;

-- Para la página de reservas: vacaciones aprobadas
CREATE OR REPLACE VIEW vista_vacaciones_publicas AS
SELECT barbero_id, fecha_inicio, fecha_fin
FROM vacaciones_barberos
WHERE estado = 'aprobado'
  AND fecha_fin >= DATE(CONVERT_TZ(UTC_TIMESTAMP(), '+00:00', '-05:00'));

-- Solo para el admin: qué barberos tienen cuenta
CREATE OR REPLACE VIEW vista_accesos_barberos AS
SELECT b.id AS barbero_id, b.nombre AS barbero, u.correo, u.ultimo_ingreso,
       IF(u.id IS NULL, 'Sin cuenta', 'Con cuenta') AS diagnostico
FROM barberos b
LEFT JOIN perfiles p ON p.barbero_id = b.id
LEFT JOIN usuarios u ON u.id = p.id;
