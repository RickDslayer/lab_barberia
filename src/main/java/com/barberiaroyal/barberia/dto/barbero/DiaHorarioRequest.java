package com.barberiaroyal.barberia.dto.barbero;

import java.util.List;

/** Hora civil HH:mm; 24:00 solo como fin. Los días omitidos no se editan. */
public record DiaHorarioRequest(Integer dia, Boolean activo, List<Bloque> bloques) {
    public record Bloque(String inicio, String fin) {}
}
