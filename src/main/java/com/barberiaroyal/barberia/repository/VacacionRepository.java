package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.dto.vacacion.VacacionResponse;
import com.barberiaroyal.barberia.dto.vacacion.VacacionAdminResponse;
import com.barberiaroyal.barberia.dto.vacacion.VacacionAdminRequest;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Acceso a la tabla compartida; las escrituras requieren bloqueo previo del padre. */
@Repository
public class VacacionRepository {
    private final JdbcTemplate jdbc;
    private static final String COLUMNAS = "id, fecha_inicio, fecha_fin, motivo, estado, creado_en";
    private static final RowMapper<VacacionResponse> FILA = (rs, i) -> new VacacionResponse(
            rs.getLong("id"), rs.getObject("fecha_inicio", LocalDate.class),
            rs.getObject("fecha_fin", LocalDate.class), rs.getString("motivo"),
            rs.getString("estado"), rs.getTimestamp("creado_en", Calendar.getInstance(TimeZone.getTimeZone("UTC"))).toInstant());

    public VacacionRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<VacacionResponse> listar(long barberoId) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM vacaciones_barberos WHERE barbero_id=? "
                + "ORDER BY fecha_inicio DESC, id DESC", FILA, barberoId);
    }

    public boolean hayCruce(long barberoId, LocalDate inicio, LocalDate fin) {
        return !jdbc.queryForList("""
                SELECT id FROM vacaciones_barberos
                WHERE barbero_id=? AND estado IN ('pendiente','aprobado')
                  AND fecha_inicio<=? AND fecha_fin>=?
                LIMIT 1 FOR UPDATE
                """, Long.class, barberoId, fin, inicio).isEmpty();
    }

    public VacacionResponse insertarPendiente(long barberoId, LocalDate inicio, LocalDate fin, String motivo) {
        jdbc.update("""
                INSERT INTO vacaciones_barberos(barbero_id,fecha_inicio,fecha_fin,motivo,estado)
                VALUES (?,?,?,?,'pendiente')
                """, barberoId, inicio, fin, motivo);
        long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return buscarPropiaActual(barberoId, id).orElseThrow();
    }

    public int retirarPendiente(long barberoId, long id) {
        return jdbc.update("DELETE FROM vacaciones_barberos WHERE id=? AND barbero_id=? AND estado='pendiente'",
                id, barberoId);
    }

    public Optional<VacacionResponse> buscarPropiaActual(long barberoId, long id) {
        return jdbc.query("SELECT " + COLUMNAS + " FROM vacaciones_barberos WHERE id=? AND barbero_id=? FOR UPDATE",
                FILA, id, barberoId).stream().findFirst();
    }

    private static final String ADMIN = """
            SELECT v.id, v.barbero_id, b.nombre AS nombre_barbero, v.fecha_inicio, v.fecha_fin,
                   v.motivo, v.estado, v.creado_en
            FROM vacaciones_barberos v JOIN barberos b ON b.id=v.barbero_id
            """;
    private static final RowMapper<VacacionAdminResponse> FILA_ADMIN = (rs,i) -> new VacacionAdminResponse(
            rs.getLong("id"), rs.getLong("barbero_id"), rs.getString("nombre_barbero"),
            rs.getObject("fecha_inicio", LocalDate.class), rs.getObject("fecha_fin", LocalDate.class),
            rs.getString("motivo"), rs.getString("estado"),
            rs.getTimestamp("creado_en", Calendar.getInstance(TimeZone.getTimeZone("UTC"))).toInstant());

    public List<VacacionAdminResponse> listarAdmin() {
        return jdbc.query(ADMIN + " ORDER BY v.fecha_inicio DESC,v.id DESC", FILA_ADMIN);
    }

    public Optional<VacacionAdminResponse> buscarAdmin(long id) {
        return jdbc.query(ADMIN + " WHERE v.id=?", FILA_ADMIN,id).stream().findFirst();
    }

    public long contarPendientes() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM vacaciones_barberos WHERE estado='pendiente'", Long.class);
    }

    public boolean hayCruceAdmin(long barberoId, LocalDate inicio, LocalDate fin, Long excepto) {
        return !jdbc.queryForList("""
                SELECT id FROM vacaciones_barberos
                WHERE barbero_id=? AND estado IN ('pendiente','aprobado')
                  AND fecha_inicio<=? AND fecha_fin>=? AND (? IS NULL OR id<>?)
                LIMIT 1 FOR UPDATE
                """, Long.class,barberoId,fin,inicio,excepto,excepto).isEmpty();
    }

    public VacacionAdminResponse insertarAdmin(VacacionAdminRequest datos) {
        jdbc.update("""
                INSERT INTO vacaciones_barberos(barbero_id,fecha_inicio,fecha_fin,motivo,estado)
                VALUES (?,?,?,?,?)
                """,datos.barberoId(),datos.fechaInicio(),datos.fechaFin(),datos.motivo(),datos.estado());
        long id=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        return buscarAdmin(id).orElseThrow();
    }

    public int editarAdmin(long id,long propietario,VacacionAdminRequest datos) {
        return jdbc.update("""
                UPDATE vacaciones_barberos SET barbero_id=?,fecha_inicio=?,fecha_fin=?,motivo=?,estado=?
                WHERE id=? AND barbero_id=?
                """,datos.barberoId(),datos.fechaInicio(),datos.fechaFin(),datos.motivo(),datos.estado(),id,propietario);
    }

    public int resolverAdmin(long id,long propietario,String esperado,String estado) {
        return jdbc.update("UPDATE vacaciones_barberos SET estado=? WHERE id=? AND barbero_id=? AND estado=?",
            estado,id,propietario,esperado);
    }

    public int eliminarAdmin(long id,long propietario,String esperado) {
        return jdbc.update("DELETE FROM vacaciones_barberos WHERE id=? AND barbero_id=? AND estado=?",
            id,propietario,esperado);
    }
}
