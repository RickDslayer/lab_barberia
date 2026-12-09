package com.barberiaroyal.barberia.repository;

import java.time.LocalDate;
import java.time.LocalTime;

public interface AgendaProjection {

    Long getId();

    LocalDate getFecha();

    LocalTime getHoraInicio();

    LocalTime getHoraFin();

    String getEstado();

    String getNombreCliente();

    String getNombreServicioPrincipal();

    String getCorreoCliente();
}