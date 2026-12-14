package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Perfiles;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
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
}
