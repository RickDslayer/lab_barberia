package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Cita_servicios;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.NoRepositoryBean;

import java.util.List;

@NoRepositoryBean
public interface CitaServiciosRepository
        extends Repository<Cita_servicios, Cita_servicios> {

    @Query("SELECT cs.servicio.nombre FROM Cita_servicios cs " +
            "WHERE cs.cita.id = :citaId ORDER BY cs.orden, cs.servicio.id")
    List<String> buscarServicios(@Param("citaId") Long citaId);
}