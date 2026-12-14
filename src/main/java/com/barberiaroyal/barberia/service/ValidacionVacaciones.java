package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.vacacion.VacacionRequest;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import java.time.LocalDate;
import java.util.LinkedHashMap;

public final class ValidacionVacaciones {
    private ValidacionVacaciones() {}

    public static VacacionRequest validarSolicitud(VacacionRequest datos, LocalDate hoy) {
        var errores = new LinkedHashMap<String, String>();
        if (datos == null) throw new VacacionInvalidaException(java.util.Map.of("fechaInicio", "Indica las fechas."));
        LocalDate inicio = datos.fechaInicio(), fin = datos.fechaFin();
        boolean inicioValido = inicio != null && !inicio.isBefore(hoy) && !inicio.isAfter(hoy.plusDays(365));
        if (!inicioValido) errores.put("fechaInicio", "Elige una fecha desde hoy hasta 365 días después.");
        if (fin == null || (inicioValido && (fin.isBefore(inicio) || fin.isAfter(inicio.plusDays(60)))))
            errores.put("fechaFin", "Elige una fecha desde el inicio hasta 60 días después.");
        String motivo = normalizarMotivo(datos.motivo());
        if (motivo != null && motivo.codePointCount(0, motivo.length()) > 120)
            errores.put("motivo", "El motivo no puede superar 120 caracteres.");
        if (!errores.isEmpty()) throw new VacacionInvalidaException(errores);
        return new VacacionRequest(inicio, fin, motivo);
    }

    public static String normalizarMotivo(String motivo) {
        if (motivo == null) return null;
        String limpio = motivo.replaceAll("(?U)\\s+", " ").strip();
        return limpio.isEmpty() ? null : limpio;
    }
}
