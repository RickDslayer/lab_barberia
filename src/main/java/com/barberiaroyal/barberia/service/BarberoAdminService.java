package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.barbero.*;
import com.barberiaroyal.barberia.entity.Barberos;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.repository.HorarioRepository;
import com.barberiaroyal.barberia.repository.PerfilRepository;
import com.barberiaroyal.barberia.repository.VacacionRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class BarberoAdminService {
    private final BarberoRepository repo;
    private final CitasRepository citas;
    private final PerfilRepository perfiles;
    private final HorarioRepository horarios;
    private final VacacionRepository vacaciones;
    private final EntityManager em;

    public BarberoAdminService(BarberoRepository repo, CitasRepository citas, PerfilRepository perfiles,
                               HorarioRepository horarios, VacacionRepository vacaciones, EntityManager em) {
        this.repo = repo;
        this.citas = citas;
        this.perfiles = perfiles;
        this.horarios = horarios;
        this.vacaciones = vacaciones;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public List<BarberoResponse> listar() {
        return repo.findAllByOrderByNombreAscIdAsc().stream().map(this::respuesta).toList();
    }

    @Transactional
    public BarberoResponse crear(BarberoRequest datos) {
        Barberos b = repo.saveAndFlush(new Barberos(datos.nombre(), datos.telefono(), datos.activo()));
        em.refresh(b);
        return respuesta(b);
    }

    @Transactional
    public BarberoResponse editar(long id, BarberoRequest datos) {
        Barberos b = buscar(id);
        b.editar(datos.nombre(), datos.telefono(), datos.activo());
        repo.flush();
        return respuesta(b);
    }

    @Transactional
    public void eliminar(long id) {
        Barberos b = buscar(id);
        List<String> referencias = new ArrayList<>();
        if (citas.existsByBarberos_Id(id)) referencias.add("citas");
        if (perfiles.existsByBarbero_Id(id)) referencias.add("perfiles");
        if (horarios.existsByBarberoId(id)) referencias.add("horarios_barberos");
        if (vacaciones.existsByBarberoId(id)) referencias.add("vacaciones_barberos");
        if (!referencias.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El barbero tiene referencias en " + String.join(", ", referencias) + ". Desactívalo para conservar su historial.");
        }
        try {
            repo.delete(b);
            repo.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El barbero tiene referencias. Desactívalo para conservar su historial.", e);
        }
    }

    private Barberos buscar(long id) {
        return repo.bloquear(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no existe."));
    }

    private BarberoResponse respuesta(Barberos b) {
        return new BarberoResponse(b.getId(), b.getNombre(), b.getTelefono(), b.isActivo(), b.getCreadoEn(),
                horarios.jornadas(b.getId()));
    }
}
