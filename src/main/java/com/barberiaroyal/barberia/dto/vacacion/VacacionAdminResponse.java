package com.barberiaroyal.barberia.dto.vacacion;
import java.time.Instant;
import java.time.LocalDate;

public record VacacionAdminResponse(long id, long barberoId, String nombreBarbero,
    LocalDate fechaInicio, LocalDate fechaFin, String motivo, String estado, Instant creadoEn) {}
