package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conteo informativo de cabeceras; nunca modifica una cita. */
@Service
public class ImpactoVacacionesService {
    private final CitasRepository citas;

    public ImpactoVacacionesService(CitasRepository citas) {
        this.citas = citas;
    }

    @Transactional(readOnly = true)
    public long contar(long barberoId, LocalDate inicio, LocalDate fin) {
        return citas.contarAfectadasPorVacaciones(barberoId, inicio, fin);
    }
}
