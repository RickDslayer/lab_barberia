package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.HorariosBarberos;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Datos para calcular la disponibilidad pública. Solo barberos activos.
 * Las horas se devuelven en segundos con TIME_TO_SEC: así el 24:00 de fin de día no pasa por LocalTime.
 */
public interface DisponibilidadRepository extends Repository<HorariosBarberos, Long> {

    record Jornada(long barberoId, String nombre, int dia, int inicio, int fin) {}
    record Vacacion(long barberoId, LocalDate inicio, LocalDate fin) {}
    record Cita(long barberoId, LocalDate fecha, int inicio, int fin) {}

    @Query("""
            select new com.barberiaroyal.barberia.repository.DisponibilidadRepository$Jornada(
                b.id, b.nombre, h.diaSemana,
                cast(function('TIME_TO_SEC', h.horaInicio) as Integer),
                cast(function('TIME_TO_SEC', h.horaFin) as Integer))
            from HorariosBarberos h join Barberos b on b.id = h.barberoId
            where h.activo = true and b.activo = true
            order by b.id, h.horaInicio
            """)
    List<Jornada> jornadasActivas();

    @Query("""
            select new com.barberiaroyal.barberia.repository.DisponibilidadRepository$Vacacion(
                v.barberoId, v.fechaInicio, v.fechaFin)
            from VacacionesBarberos v join Barberos b on b.id = v.barberoId
            where b.activo = true and v.estado = 'aprobado'
              and v.fechaInicio <= :hasta and v.fechaFin >= :desde
            """)
    List<Vacacion> vacacionesAprobadas(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);

    @Query("""
            select new com.barberiaroyal.barberia.repository.DisponibilidadRepository$Cita(
                b.id, c.fecha,
                cast(function('TIME_TO_SEC', c.hora_inicio) as Integer),
                cast(function('TIME_TO_SEC', c.hora_fin) as Integer))
            from Citas c join c.barberos b
            where b.activo = true and c.estado <> 'cancelada' and c.fecha between :desde and :hasta
            """)
    List<Cita> citasOcupadas(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
