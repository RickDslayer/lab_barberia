package com.barberiaroyal.barberia.dto.vacacion;
import java.time.LocalDate;

public record VacacionAdminRequest(Long barberoId, LocalDate fechaInicio, LocalDate fechaFin,
    String motivo, String estado, VacacionAdminResponse original) {}
