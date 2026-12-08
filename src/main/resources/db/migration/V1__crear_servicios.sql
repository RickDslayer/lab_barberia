CREATE TABLE servicios (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(60) NOT NULL,
    descripcion TEXT,
    precio DECIMAL(19,4) NOT NULL,
    duracion_minutos INT NOT NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    icono VARCHAR(20),
    CHECK (CHAR_LENGTH(TRIM(nombre)) BETWEEN 3 AND 60),
    CHECK (precio >= 0),
    CHECK (duracion_minutos > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
