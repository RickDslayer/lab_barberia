package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.barbero.*;
import com.barberiaroyal.barberia.entity.Barberos;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class BarberoAdminService {
    private final BarberoRepository repo;
    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public BarberoAdminService(BarberoRepository repo, JdbcTemplate jdbc, EntityManager em) {
        this.repo = repo;
        this.jdbc = jdbc;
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
        for (String tabla : List.of("citas", "perfiles", "horarios_barberos", "vacaciones_barberos")) {
            if (Boolean.TRUE.equals(jdbc.queryForObject(
                    "SELECT EXISTS(SELECT 1 FROM " + tabla + " WHERE barbero_id = ?)", Boolean.class, id))) {
                referencias.add(tabla);
            }
        }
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
        var horarios = jdbc.query("""
                SELECT dia_semana, hora_inicio, hora_fin, activo
                FROM horarios_barberos WHERE barbero_id = ?
                ORDER BY dia_semana, hora_inicio
                """, (rs, n) -> new BarberoResponse.Jornada(rs.getInt(1), rs.getString(2),
                rs.getString(3), rs.getBoolean(4)), b.getId());
        return new BarberoResponse(b.getId(), b.getNombre(), b.getTelefono(), b.isActivo(), b.getCreadoEn(), horarios);
    }
}
