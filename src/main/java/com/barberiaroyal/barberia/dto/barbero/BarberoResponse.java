package com.barberiaroyal.barberia.dto.barbero;
import java.util.List;
import java.time.Instant;
public record BarberoResponse(Long id, String nombre, String telefono, boolean activo,
                              Instant creadoEn, List<Jornada> horarios) {
    public record Jornada(int diaSemana, String horaInicio, String horaFin, boolean activo) {}
}
