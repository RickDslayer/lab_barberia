package com.barberiaroyal.barberia.dto.servicio;
import jakarta.validation.constraints.NotNull;
public record ServicioActivoRequest(@NotNull Boolean activo) {}
