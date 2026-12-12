package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.BloqueoFechaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;

@Service
public class BloqueoFechaService {

    private final BloqueoFechaRepository repositorio;

    public BloqueoFechaService(
            BloqueoFechaRepository repositorio) {

        this.repositorio = repositorio;
    }

    // Bloquear una fecha dentro de una transacción existente.
    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquear(LocalDate fecha) {

        repositorio.crearFecha(fecha);
        repositorio.bloquearFecha(fecha);
    }

    // Bloquear ambas fechas en orden cronológico.
    @Transactional(propagation = Propagation.MANDATORY)
    public void bloquearFechas(
            LocalDate fechaOriginal,
            LocalDate fechaNueva) {

        if (fechaOriginal.equals(fechaNueva)) {

            bloquear(fechaOriginal);

        } else if (fechaOriginal.isBefore(fechaNueva)) {

            bloquear(fechaOriginal);
            bloquear(fechaNueva);

        } else {

            bloquear(fechaNueva);
            bloquear(fechaOriginal);
        }
    }
}