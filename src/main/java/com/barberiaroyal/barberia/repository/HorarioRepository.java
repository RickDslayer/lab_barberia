package com.barberiaroyal.barberia.repository;

import java.util.List;
import com.barberiaroyal.barberia.dto.barbero.BarberoResponse.Jornada;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** TIME se lee como texto: java.time.LocalTime no admite 24:00. */
@Repository
public class HorarioRepository {
    public record Fila(long id, int dia, String inicio, String fin, boolean activo) {
        public Jornada respuesta() { return new Jornada(dia, inicio, fin, activo); }
    }
    private final JdbcTemplate jdbc;
    public HorarioRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Fila> bloquearYLeer(long barberoId) {
        return jdbc.query("""
                SELECT id, dia_semana, hora_inicio, hora_fin, activo
                FROM horarios_barberos WHERE barbero_id = ?
                ORDER BY dia_semana, hora_inicio FOR UPDATE
                """, (rs, n) -> new Fila(rs.getLong(1), rs.getInt(2),
                rs.getString(3), rs.getString(4), rs.getBoolean(5)), barberoId);
    }
    public void insertar(long barberoId, int dia, String inicio, String fin, boolean activo) {
        jdbc.update("""
                INSERT INTO horarios_barberos(barbero_id, dia_semana, hora_inicio, hora_fin, activo)
                VALUES (?, ?, ?, ?, ?)
                """, barberoId, dia, inicio, fin, activo);
    }
    public void actualizar(long id, long barberoId, String fin, boolean activo) {
        jdbc.update("UPDATE horarios_barberos SET hora_fin = ?, activo = ? WHERE id = ? AND barbero_id = ?",
                fin, activo, id, barberoId);
    }
    public void retirar(long id, long barberoId) {
        jdbc.update("DELETE FROM horarios_barberos WHERE id = ? AND barbero_id = ?", id, barberoId);
    }
}
