package com.barberiaroyal.barberia.dto.cita;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ComprobanteDto(long id, String nombreCliente, String nombreBarbero,
                             LocalDate fecha, String horaInicio, String horaFin,
                             int duracionMinutos, BigDecimal total, List<Detalle> servicios) {
    public record Detalle(long id, String nombre, int orden, BigDecimal precio, int duracionMinutos) {}
}
