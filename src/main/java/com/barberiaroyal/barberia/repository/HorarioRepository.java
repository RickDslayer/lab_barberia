package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.dto.barbero.BarberoResponse.Jornada;
import com.barberiaroyal.barberia.entity.HorariosBarberos;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Bloques de la jornada semanal. Las horas son texto "HH:mm:ss" (LocalTime no admite 24:00).
 * Inserciones, cambios y retiros se ejecutan en el momento y en el orden en que se piden:
 * así la clave única (barbero, día, hora de inicio) nunca ve un estado intermedio.
 */
public interface HorarioRepository extends JpaRepository<HorariosBarberos, Long> {
    record Fila(long id, int dia, String inicio, String fin, boolean activo) {
        public Jornada respuesta() { return new Jornada(dia, inicio, fin, activo); }

        static Fila de(HorariosBarberos h) {
            return new Fila(h.getId(), h.getDiaSemana(), h.getHoraInicio(), h.getHoraFin(), h.isActivo());
        }
    }

    List<HorariosBarberos> findByBarberoIdOrderByDiaSemanaAscHoraInicioAsc(long barberoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from HorariosBarberos h where h.barberoId = :barberoId order by h.diaSemana, h.horaInicio")
    List<HorariosBarberos> bloquearPorBarbero(@Param("barberoId") long barberoId);

    // Lectura sin bloqueo para el listado administrativo.
    default List<Jornada> jornadas(long barberoId) {
        return findByBarberoIdOrderByDiaSemanaAscHoraInicioAsc(barberoId).stream()
                .map(h -> Fila.de(h).respuesta()).toList();
    }

    default List<Fila> bloquearYLeer(long barberoId) {
        return bloquearPorBarbero(barberoId).stream().map(Fila::de).toList();
    }

    default void insertar(long barberoId, int dia, String inicio, String fin, boolean activo) {
        saveAndFlush(new HorariosBarberos(barberoId, dia, inicio, fin, activo));
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HorariosBarberos h set h.horaFin = :fin, h.activo = :activo where h.id = :id and h.barberoId = :barberoId")
    void actualizar(@Param("id") long id, @Param("barberoId") long barberoId,
                    @Param("fin") String fin, @Param("activo") boolean activo);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from HorariosBarberos h where h.id = :id and h.barberoId = :barberoId")
    void retirar(@Param("id") long id, @Param("barberoId") long barberoId);

    boolean existsByBarberoId(long barberoId);
}
