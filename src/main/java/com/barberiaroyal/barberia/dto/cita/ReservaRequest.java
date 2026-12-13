package com.barberiaroyal.barberia.dto.cita;

import java.time.LocalDate;
import java.util.List;

public record ReservaRequest(String nombre, String correo, List<Long> servicioIds,
                             Long barberoId, LocalDate fecha, String hora) {}
