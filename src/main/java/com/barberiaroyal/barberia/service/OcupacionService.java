package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@Service
public class OcupacionService {
    private final CitasRepository citas;

    public OcupacionService(CitasRepository citas) {
        this.citas = citas;
    }

    // Los cuatro límites están en segundos. Dos turnos pueden tocarse.
    public static boolean seCruzan(int inicio, int fin, int otroInicio, int otroFin) {
        return inicio < otroFin && otroInicio < fin;
    }

    // Llamar después de bloquear la fecha. FOR UPDATE lee la última versión.
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean hayCruce(long barberoId, LocalDate fecha, int inicio, int fin, Long exceptoId) {
        var horarios = citas.buscarHorariosOcupadosParaActualizar(barberoId, fecha, exceptoId);
        for (Object[] fila : horarios) {
            int desde = ((Number) fila[0]).intValue();
            int hasta = ((Number) fila[1]).intValue();
            if (seCruzan(inicio, fin, desde, hasta)) return true;
        }
        return false;
    }
}
