package com.barberiaroyal.barberia.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * A-05: cuentas de acceso de los barberos (usuarios + perfiles) en MySQL local.
 * Las contraseñas de práctica se guardan en texto plano, igual que en el inicio de sesión local.
 */
@Service
public class AccesoAdminService {

    /** sin_cuenta: no hay perfil; pendiente: perfil importado sin credenciales;
     *  sin_ingreso: credenciales sin primer ingreso; activa: ya ingresó alguna vez. */
    public record Acceso(long barberoId, String barbero, boolean activo, String correo,
                         LocalDateTime ultimoIngreso, String estado) {}

    private final JdbcTemplate jdbc;

    public AccesoAdminService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Acceso> listar() {
        return jdbc.query("""
                SELECT b.id, b.nombre, b.activo, p.id AS perfil_id, u.correo,
                       u.contrasena IS NOT NULL AS tiene_clave, u.ultimo_ingreso
                FROM barberos b
                LEFT JOIN perfiles p ON p.barbero_id = b.id
                LEFT JOIN usuarios u ON u.id = p.id
                ORDER BY b.nombre, b.id
                """, (fila, n) -> {
            String correo = fila.getString("correo");
            LocalDateTime ingreso = fila.getObject("ultimo_ingreso", LocalDateTime.class);
            String estado = fila.getObject("perfil_id") == null ? "sin_cuenta"
                    : correo == null || !fila.getBoolean("tiene_clave") ? "pendiente"
                    : ingreso == null ? "sin_ingreso" : "activa";
            return new Acceso(fila.getLong("id"), fila.getString("nombre"), fila.getBoolean("activo"),
                    correo, ingreso, estado);
        });
    }

    /**
     * Crea la cuenta del barbero o completa la de un perfil importado sin credenciales.
     * Bloquea la fila del barbero para que dos altas simultáneas se atiendan una tras otra.
     */
    @Transactional
    public Acceso crearOEnlazar(long barberoId, String correo, String clave) {
        String correoNormalizado = correo.strip().toLowerCase(Locale.ROOT);

        List<String> nombres = jdbc.queryForList(
                "SELECT nombre FROM barberos WHERE id = ? FOR UPDATE", String.class, barberoId);
        if (nombres.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no existe.");
        }

        List<Long> perfiles = jdbc.queryForList("""
                SELECT p.id FROM perfiles p JOIN usuarios u ON u.id = p.id
                WHERE p.barbero_id = ? FOR UPDATE
                """, Long.class, barberoId);

        try {
            if (perfiles.isEmpty()) {
                jdbc.update("INSERT INTO usuarios (correo, contrasena) VALUES (?, ?)", correoNormalizado, clave);
                Long usuarioId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
                jdbc.update("INSERT INTO perfiles (id, nombre, rol, barbero_id) VALUES (?, ?, 'barbero', ?)",
                        usuarioId, nombres.getFirst(), barberoId);
            } else {
                // Perfil existente (por ejemplo, importado): solo se completa si aún no tiene credenciales.
                int completadas = jdbc.update("""
                        UPDATE usuarios SET correo = ?, contrasena = ?
                        WHERE id = ? AND (correo IS NULL OR contrasena IS NULL)
                        """, correoNormalizado, clave, perfiles.getFirst());
                if (completadas == 0) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "El barbero ya tiene una cuenta de acceso.");
                }
            }
        } catch (DuplicateKeyException e) {
            // Índices únicos: usuarios.correo y perfiles.barbero_id. La transacción se revierte completa.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está asignado a otra cuenta.", e);
        }

        return listar().stream().filter(a -> a.barberoId() == barberoId).findFirst().orElseThrow();
    }

    /** Cambia solo usuarios.contrasena de la cuenta enlazada al barbero. */
    @Transactional
    public void cambiarClave(long barberoId, String clave) {
        int cambiadas = jdbc.update("""
                UPDATE usuarios u JOIN perfiles p ON p.id = u.id
                SET u.contrasena = ?
                WHERE p.barbero_id = ? AND u.correo IS NOT NULL
                """, clave, barberoId);
        if (cambiadas == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no tiene una cuenta de acceso.");
        }
    }
}
