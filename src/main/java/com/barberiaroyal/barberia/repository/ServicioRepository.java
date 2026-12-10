package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Servicio;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    public boolean existsByNombreIgnoreCase(String nombre);
    public boolean existsByNombreIgnoreCaseAndExistsById(String nombre, long id);
}