package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.dto.vacacion.VacacionAdminRequest;
import com.barberiaroyal.barberia.dto.vacacion.VacacionAdminResponse;
import com.barberiaroyal.barberia.dto.vacacion.VacacionResponse;
import com.barberiaroyal.barberia.entity.VacacionesBarberos;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Acceso a la tabla compartida; las escrituras requieren bloqueo previo del padre.
 * Las lecturas devuelven DTO (siempre consultan la base). Las escrituras condicionales usan
 * UPDATE/DELETE inmediatos: el número de filas afectadas indica si el estado esperado seguía vigente.
 */
public interface VacacionRepository extends JpaRepository<VacacionesBarberos, Long> {

    String PROPIA = """
            select new com.barberiaroyal.barberia.dto.vacacion.VacacionResponse(
                v.id, v.fechaInicio, v.fechaFin, v.motivo, v.estado, v.creadoEn)
            from VacacionesBarberos v
            """;
    String ADMIN = """
            select new com.barberiaroyal.barberia.dto.vacacion.VacacionAdminResponse(
                v.id, v.barberoId, b.nombre, v.fechaInicio, v.fechaFin, v.motivo, v.estado, v.creadoEn)
            from VacacionesBarberos v join Barberos b on b.id = v.barberoId
            """;
    String CRUCE = """
            select v from VacacionesBarberos v
            where v.barberoId = :barberoId and v.estado in ('pendiente', 'aprobado')
              and v.fechaInicio <= :fin and v.fechaFin >= :inicio
            """;

    @Query(PROPIA + " where v.barberoId = :barberoId order by v.fechaInicio desc, v.id desc")
    List<VacacionResponse> listar(@Param("barberoId") long barberoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(CRUCE)
    List<VacacionesBarberos> bloquearCruces(@Param("barberoId") long barberoId,
                                            @Param("inicio") LocalDate inicio, @Param("fin") LocalDate fin);

    default boolean hayCruce(long barberoId, LocalDate inicio, LocalDate fin) {
        return !bloquearCruces(barberoId, inicio, fin).isEmpty();
    }

    default VacacionResponse insertarPendiente(long barberoId, LocalDate inicio, LocalDate fin, String motivo) {
        var vacacion = saveAndFlush(new VacacionesBarberos(barberoId, inicio, fin, motivo, "pendiente"));
        return buscarPropiaActual(barberoId, vacacion.getId()).orElseThrow();
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from VacacionesBarberos v where v.id = :id and v.barberoId = :barberoId and v.estado = 'pendiente'")
    int retirarPendiente(@Param("barberoId") long barberoId, @Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VacacionesBarberos v where v.id = :id and v.barberoId = :barberoId")
    Optional<VacacionesBarberos> bloquearPropia(@Param("barberoId") long barberoId, @Param("id") long id);

    @Query(PROPIA + " where v.id = :id and v.barberoId = :barberoId")
    Optional<VacacionResponse> leerPropia(@Param("barberoId") long barberoId, @Param("id") long id);

    // Bloquea la fila y devuelve su estado actual.
    default Optional<VacacionResponse> buscarPropiaActual(long barberoId, long id) {
        return bloquearPropia(barberoId, id).flatMap(v -> leerPropia(barberoId, id));
    }

    @Query(ADMIN + " order by v.fechaInicio desc, v.id desc")
    List<VacacionAdminResponse> listarAdmin();

    @Query(ADMIN + " where v.id = :id")
    Optional<VacacionAdminResponse> buscarAdmin(@Param("id") long id);

    @Query("select count(v) from VacacionesBarberos v where v.estado = 'pendiente'")
    long contarPendientes();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(CRUCE + " and (:excepto is null or v.id <> :excepto)")
    List<VacacionesBarberos> bloquearCrucesAdmin(@Param("barberoId") long barberoId, @Param("inicio") LocalDate inicio,
                                                 @Param("fin") LocalDate fin, @Param("excepto") Long excepto);

    default boolean hayCruceAdmin(long barberoId, LocalDate inicio, LocalDate fin, Long excepto) {
        return !bloquearCrucesAdmin(barberoId, inicio, fin, excepto).isEmpty();
    }

    default VacacionAdminResponse insertarAdmin(VacacionAdminRequest datos) {
        var vacacion = saveAndFlush(new VacacionesBarberos(datos.barberoId(), datos.fechaInicio(),
                datos.fechaFin(), datos.motivo(), datos.estado()));
        return buscarAdmin(vacacion.getId()).orElseThrow();
    }

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VacacionesBarberos v
            set v.barberoId = :#{#datos.barberoId()}, v.fechaInicio = :#{#datos.fechaInicio()},
                v.fechaFin = :#{#datos.fechaFin()}, v.motivo = :#{#datos.motivo()}, v.estado = :#{#datos.estado()}
            where v.id = :id and v.barberoId = :propietario
            """)
    int editarAdmin(@Param("id") long id, @Param("propietario") long propietario,
                    @Param("datos") VacacionAdminRequest datos);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update VacacionesBarberos v set v.estado = :estado
            where v.id = :id and v.barberoId = :propietario and v.estado = :esperado
            """)
    int resolverAdmin(@Param("id") long id, @Param("propietario") long propietario,
                      @Param("esperado") String esperado, @Param("estado") String estado);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from VacacionesBarberos v where v.id = :id and v.barberoId = :propietario and v.estado = :esperado")
    int eliminarAdmin(@Param("id") long id, @Param("propietario") long propietario, @Param("esperado") String esperado);

    boolean existsByBarberoId(long barberoId);
}
