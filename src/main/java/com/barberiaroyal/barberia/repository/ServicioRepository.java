package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.entity.Servicios;
import java.util.List;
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

    @Query(value = "SELECT COUNT(*) FROM cita_servicios WHERE servicio_id = :id", nativeQuery = true )
    long contarDetallesPorServicio(@Param("id") Long id);
}
