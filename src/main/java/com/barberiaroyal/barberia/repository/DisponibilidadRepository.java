package com.barberiaroyal.barberia.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public class DisponibilidadRepository {

    public record Jornada(long barberoId, String nombre, int dia, int inicio, int fin) {}
    public record Vacacion(long barberoId, LocalDate inicio, LocalDate fin) {}
    public record Cita(long barberoId, LocalDate fecha, int inicio, int fin) {}

    private final JdbcTemplate jdbc;

    public DisponibilidadRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Jornada> jornadasActivas() {
        return jdbc.query("""
                SELECT b.id, b.nombre, h.dia_semana,
                       TIME_TO_SEC(h.hora_inicio) AS inicio, TIME_TO_SEC(h.hora_fin) AS fin
                FROM horarios_barberos h
                JOIN barberos b ON b.id = h.barbero_id
                WHERE h.activo = 1 AND b.activo = 1
                ORDER BY b.id, h.hora_inicio
                """, (fila, i) -> new Jornada(fila.getLong("id"), fila.getString("nombre"),
                fila.getInt("dia_semana"), fila.getInt("inicio"), fila.getInt("fin")));
    }

    public List<Vacacion> vacacionesAprobadas(LocalDate desde, LocalDate hasta) {
        return jdbc.query("""
                SELECT v.barbero_id, v.fecha_inicio, v.fecha_fin
                FROM vacaciones_barberos v JOIN barberos b ON b.id = v.barbero_id
                WHERE b.activo = 1 AND v.estado = 'aprobado'
                  AND v.fecha_inicio <= ? AND v.fecha_fin >= ?
                """, (fila, i) -> new Vacacion(fila.getLong("barbero_id"),
                fila.getObject("fecha_inicio", LocalDate.class), fila.getObject("fecha_fin", LocalDate.class)),
                hasta, desde);
    }

    public List<Cita> citasOcupadas(LocalDate desde, LocalDate hasta) {
        return jdbc.query("""
                SELECT c.barbero_id, c.fecha,
                       TIME_TO_SEC(c.hora_inicio) AS inicio, TIME_TO_SEC(c.hora_fin) AS fin
                FROM citas c JOIN barberos b ON b.id = c.barbero_id
                WHERE b.activo = 1 AND c.estado <> 'cancelada' AND c.fecha BETWEEN ? AND ?
                """, (fila, i) -> new Cita(fila.getLong("barbero_id"),
                fila.getObject("fecha", LocalDate.class), fila.getInt("inicio"), fila.getInt("fin")), desde, hasta);
    }
}
