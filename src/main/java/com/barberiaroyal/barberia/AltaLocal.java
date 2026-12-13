package com.barberiaroyal.barberia;

import java.util.Locale;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("alta-local")
class AltaLocal implements ApplicationRunner {
    private final Environment entorno;
    private final JdbcTemplate jdbc;

    AltaLocal(Environment entorno, JdbcTemplate jdbc) {
        this.entorno = entorno;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        String correo = entorno.getRequiredProperty("BARBERIA_ALTA_CORREO").strip().toLowerCase(Locale.ROOT);
        String clave = entorno.getRequiredProperty("BARBERIA_ALTA_CLAVE");
        if (!correo.matches("[^\\s@]+@[^\\s@]+") || correo.length() > 100 ||
                clave.isBlank() || clave.length() < 8 || clave.length() > 128) {
            throw new IllegalArgumentException("Revisa el correo y la longitud de la contraseña de alta");
        }

        String origen = entorno.getProperty("BARBERIA_ALTA_UUID");
        if (origen != null) {
            int actualizadas = jdbc.update("""
                    UPDATE usuarios u JOIN perfiles p ON p.id = u.id
                    SET u.correo = ?, u.contrasena = ?
                    WHERE p.uuid_origen = ? AND u.correo IS NULL AND u.contrasena IS NULL
                    """, correo, clave, UUID.fromString(origen).toString());
            if (actualizadas != 1) {
                throw new IllegalArgumentException("El perfil importado no existe o ya tiene credenciales");
            }
            return;
        }

        String nombre = entorno.getRequiredProperty("BARBERIA_ALTA_NOMBRE").strip();
        if (nombre.isEmpty() || nombre.length() > 80) {
            throw new IllegalArgumentException("El nombre debe tener entre 1 y 80 caracteres");
        }
        jdbc.update("INSERT INTO usuarios (correo, contrasena) VALUES (?, ?)", correo, clave);
        jdbc.update("""
                INSERT INTO perfiles (id, nombre, rol)
                SELECT id, ?, 'admin' FROM usuarios WHERE correo = ?
                """, nombre, correo);
    }
}
