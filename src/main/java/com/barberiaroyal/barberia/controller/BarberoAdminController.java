package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.dto.barbero.*;
import com.barberiaroyal.barberia.service.BarberoAdminService;
import com.barberiaroyal.barberia.service.HorarioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@Tag(name = "Admin · Barberos", description = "Barberos y sus jornadas semanales.")
@RestController
@RequestMapping("/api/admin/barberos")
public class BarberoAdminController {
    private final BarberoAdminService servicio;
    private final HorarioService horarios;
    public BarberoAdminController(BarberoAdminService servicio, HorarioService horarios) {
        this.servicio = servicio;
        this.horarios = horarios;
    }

    @PutMapping("/{id}/horario")
    public List<BarberoResponse.Jornada> actualizarHorario(@PathVariable long id,
            @RequestBody List<DiaHorarioRequest> diasEditados) {
        return horarios.actualizar(id, diasEditados);
    }

    @GetMapping
    public List<BarberoResponse> listar() { return servicio.listar(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BarberoResponse crear(@Valid @RequestBody BarberoRequest datos) { return servicio.crear(datos); }

    @PutMapping("/{id}")
    public BarberoResponse editar(@PathVariable long id, @Valid @RequestBody BarberoRequest datos) {
        return servicio.editar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable long id) { servicio.eliminar(id); }
}
