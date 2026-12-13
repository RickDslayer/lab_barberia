package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.dto.barbero.*;
import com.barberiaroyal.barberia.service.BarberoAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/barberos")
public class BarberoAdminController {
    private final BarberoAdminService servicio;
    public BarberoAdminController(BarberoAdminService servicio) { this.servicio = servicio; }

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
