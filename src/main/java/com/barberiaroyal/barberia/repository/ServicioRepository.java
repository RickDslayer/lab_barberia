package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Servicios;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServicioRepository extends JpaRepository<Servicios, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    @Query(value = "SELECT COUNT(*) FROM cita_servicios WHERE servicio_id = :id", nativeQuery = true )
    long contarDetallesPorServicio(@Param("id") Long id);
}