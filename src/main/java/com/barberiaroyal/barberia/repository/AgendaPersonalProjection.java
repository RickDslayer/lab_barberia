package com.barberiaroyal.barberia.repository;

import java.time.LocalDate;

public interface AgendaPersonalProjection {

    Long getId();

    LocalDate getFecha();

    String getHoraInicio();

    String getHoraFin();

    String getEstado();

    String getNombreCliente();

    String getNombreServicioPrincipal();
}