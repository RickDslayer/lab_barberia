package com.barberiaroyal.barberia.dto.servicio;

import java.math.BigDecimal;

public record ServicioPublicoDTO(Long id, String nombre, BigDecimal precio,
                                 Integer duracionMinutos, String icono) {
}
