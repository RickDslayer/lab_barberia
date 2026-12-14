package com.barberiaroyal.barberia.dto.vacacion;

import java.time.Instant;
import java.time.LocalDate;

public record VacacionResponse(long id, LocalDate fechaInicio, LocalDate fechaFin,
                               String motivo, String estado, Instant creadoEn) {}
