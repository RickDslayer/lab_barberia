package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.dto.vacacion.*;
import com.barberiaroyal.barberia.exception.ErroresApi;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import com.barberiaroyal.barberia.service.VacacionAdminService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin · Vacaciones", description = "Solicitudes de vacaciones de todos los barberos.")
@RestController
@RequestMapping("/api/admin/vacaciones")
public class VacacionAdminController {
    private final VacacionAdminService servicio;
    public VacacionAdminController(VacacionAdminService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<VacacionAdminResponse> listar() { return servicio.listar(); }

    @GetMapping("/pendientes/conteo")
    public Map<String,Long> pendientes() { return Map.of("pendientes", servicio.pendientes()); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VacacionAdminResponse crear(@RequestBody VacacionAdminRequest datos) { return servicio.guardar(null, datos); }

    @PutMapping("/{id}")
    public VacacionAdminResponse editar(@PathVariable("id") long id, @RequestBody VacacionAdminRequest datos) {
        return servicio.guardar(id, datos);
    }

    @PatchMapping("/{id}/estado")
    public VacacionAdminResponse resolver(@PathVariable("id") long id, @RequestBody VacacionEstadoRequest datos) {
        return servicio.resolver(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable("id") long id, @RequestParam(name="estadoEsperado", required=false) String estadoEsperado,
                         @RequestHeader(name="If-Match", required=false) String versionEsperada) {
        servicio.eliminar(id, estadoEsperado, versionEsperada);
    }

    @ExceptionHandler(VacacionInvalidaException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,Object> invalida(VacacionInvalidaException e) {
        return ErroresApi.cuerpo(400, e.getMessage(), e.errores());
    }
}
