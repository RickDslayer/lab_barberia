package com.barberiaroyal.barberia.repository;

import java.time.LocalDate;

public interface AgendaProjection {

    Long getId();

    LocalDate getFecha();

    String getHoraInicio();

    String getHoraFin();

    String getEstado();

    String getNombreCliente();

    String getCorreoCliente();

    String getNombreServicioPrincipal();
}