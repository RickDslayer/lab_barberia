package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Usuarios;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UsuarioRepository extends JpaRepository<Usuarios, Long> {

    // La comparación usa la intercalación de la columna, la misma que su índice único.
    boolean existsByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, Long id);

    // A-05: cambia solo la contraseña de la cuenta con correo enlazada al barbero.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Usuarios u set u.contrasena = :clave
            where u.correo is not null
              and u.id in (select p.id from Perfiles p where p.barbero.id = :barberoId)
            """)
    int cambiarClaveDeBarbero(@Param("barberoId") long barberoId, @Param("clave") String clave);
}
