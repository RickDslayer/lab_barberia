package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Perfiles;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface PerfilRepository extends JpaRepository<Perfiles, Long> {
    // Carga usuario y barbero en la misma consulta para construir la sesión.
    @Query("""
            select p from Perfiles p
            join fetch p.usuario u
            left join fetch p.barbero
            where u.correo = :correo
            """)
    Optional<Perfiles> buscarPorCorreo(@Param("correo") String correo);

    // Perfiles enlazados a un barbero, con su cuenta (A-05).
    @Query("select p from Perfiles p join fetch p.usuario join fetch p.barbero")
    List<Perfiles> conBarbero();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Perfiles p join fetch p.usuario where p.barbero.id = :barberoId")
    Optional<Perfiles> bloquearPorBarbero(@Param("barberoId") long barberoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Perfiles p join fetch p.usuario where p.uuidOrigen = :uuid")
    Optional<Perfiles> bloquearPorUuidOrigen(@Param("uuid") String uuid);

    boolean existsByBarbero_Id(Long barberoId);
}
