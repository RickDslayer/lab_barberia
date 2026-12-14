package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.entity.Servicios;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicioRepository extends JpaRepository<Servicios, Long> {

    @Query(value = """
            SELECT id, nombre, precio, duracion_minutos, icono
            FROM servicios
            WHERE activo = 1
            ORDER BY id
            """, nativeQuery = true)
    List<ServicioPublicoDTO> listarActivos();

    boolean existsByNombreNormalizado(String nombre);

    boolean existsByNombreNormalizadoAndIdNot(String nombre, Long id);

    // Bloqueo compartido (FOR SHARE): nadie desactiva ni cambia el servicio mientras se reserva.
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select s from Servicios s where s.id = :id and s.activo = true")
    Optional<Servicios> compartirActivo(@Param("id") long id);

    @Query(value = "SELECT COUNT(*) FROM cita_servicios WHERE servicio_id = :id", nativeQuery = true )
    long contarDetallesPorServicio(@Param("id") Long id);
}
