package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.vacacion.VacacionRequest;
import com.barberiaroyal.barberia.dto.vacacion.VacacionResponse;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.repository.VacacionRepository;
import java.security.Principal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VacacionPropiaService {
    private final CitasRepository identidades;
    private final BarberoRepository barberos;
    private final VacacionRepository vacaciones;
    private final Clock reloj;

    public VacacionPropiaService(CitasRepository identidades, BarberoRepository barberos,
                                 VacacionRepository vacaciones, Clock reloj) {
        this.identidades = identidades;
        this.barberos = barberos;
        this.vacaciones = vacaciones;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public List<VacacionResponse> listar(Principal principal) {
        return vacaciones.listar(propietario(principal));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VacacionResponse solicitar(Principal principal, VacacionRequest datos) {
        long id = propietario(principal);
        var validos = ValidacionVacaciones.validarSolicitud(datos, LocalDate.now(reloj));
        bloquearPropietario(principal, id);
        if (vacaciones.hayCruce(id, validos.fechaInicio(), validos.fechaFin()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes vacaciones pendientes o aprobadas en esas fechas.");
        return vacaciones.insertarPendiente(id, validos.fechaInicio(), validos.fechaFin(), validos.motivo());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void retirar(Principal principal, long id) {
        long barberoId = propietario(principal);
        bloquearPropietario(principal, barberoId);
        if (vacaciones.retirarPendiente(barberoId, id) == 1) return;
        if (vacaciones.buscarPropiaActual(barberoId, id).isPresent())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta solicitud ya fue resuelta y no se puede retirar.");
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no existe.");
    }

    private long propietario(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        Long id = identidades.buscarBarberoIdPorCorreo(principal.getName());
        if (id == null) throw sinVinculo();
        return id;
    }

    private void bloquearPropietario(Principal principal, long id) {
        barberos.bloquear(id).orElseThrow(VacacionPropiaService::sinVinculo);
        // Leer de nuevo tras esperar: un cambio de vínculo concurrente no autoriza la escritura.
        if (propietario(principal) != id) throw sinVinculo();
    }

    private static ResponseStatusException sinVinculo() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario no tiene un barbero asociado.");
    }
}
