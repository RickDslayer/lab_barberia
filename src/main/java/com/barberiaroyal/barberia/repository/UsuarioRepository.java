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

    // Contraseñas que todavía no son un hash BCrypt ($2a$/$2b$/$2y$ y 60 caracteres).
    interface ClavePlana {
        Long getId();
        String getContrasena();
    }

    @Query("""
            select u.id as id, u.contrasena as contrasena from Usuarios u
            where u.contrasena is not null
              and (length(u.contrasena) <> 60 or u.contrasena not like '$2_$%')
            """)
    java.util.List<ClavePlana> clavesSinCifrar();

    // Solo sustituye la contraseña si sigue siendo la misma que se leyó: no pisa un cambio simultáneo.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Usuarios u set u.contrasena = :hash where u.id = :id and u.contrasena = :plana")
    int cifrarClave(@Param("id") long id, @Param("plana") String plana, @Param("hash") String hash);
}
