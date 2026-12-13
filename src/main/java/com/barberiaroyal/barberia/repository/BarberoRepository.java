package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Barberos;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface BarberoRepository extends JpaRepository<Barberos, Long> {
    List<Barberos> findAllByOrderByNombreAscIdAsc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Barberos b where b.id = :id")
    Optional<Barberos> bloquear(@Param("id") long id);
}
