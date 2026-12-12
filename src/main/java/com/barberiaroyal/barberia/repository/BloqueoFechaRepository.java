package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Citas;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface BloqueoFechaRepository
        extends JpaRepository<Citas, Long> {

    // Crear la fecha si no existe.
    // Si existe, adquirir un bloqueo exclusivo.
    @Modifying
    @Query(value = "INSERT INTO bloqueos_fecha (fecha) " +
            "VALUES (:fecha) " +
            "ON DUPLICATE KEY UPDATE fecha = :fecha",
            nativeQuery = true)
    void crearFecha(@Param("fecha") LocalDate fecha);

    // Mantener la fecha bloqueada durante la transacción.
    @Query(value = "SELECT fecha FROM bloqueos_fecha " +
            "WHERE fecha = :fecha FOR UPDATE",
            nativeQuery = true)
    LocalDate bloquearFecha(@Param("fecha") LocalDate fecha);
}