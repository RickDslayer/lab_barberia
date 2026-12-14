package com.barberiaroyal.barberia.dto.vacacion;

import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;

public record VacacionRequest(
        @NotNull(message = "Indica la fecha inicial.") LocalDate fechaInicio,
        @NotNull(message = "Indica la fecha final.") LocalDate fechaFin,
        String motivo) {}
