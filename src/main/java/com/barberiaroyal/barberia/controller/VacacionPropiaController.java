package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.dto.vacacion.VacacionRequest;
import com.barberiaroyal.barberia.dto.vacacion.VacacionResponse;
import com.barberiaroyal.barberia.exception.ErroresApi;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import com.barberiaroyal.barberia.service.VacacionPropiaService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Barbero · Vacaciones", description = "Vacaciones propias del barbero autenticado.")
@RestController
@RequestMapping("/api/barbero/vacaciones")
public class VacacionPropiaController {
    private final VacacionPropiaService servicio;

    public VacacionPropiaController(VacacionPropiaService servicio) { this.servicio = servicio; }

    @GetMapping
    public List<VacacionResponse> listar(Principal principal) { return servicio.listar(principal); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VacacionResponse solicitar(Principal principal, @Valid @RequestBody VacacionRequest datos) {
        return servicio.solicitar(principal, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirar(Principal principal, @PathVariable("id") long id) { servicio.retirar(principal, id); }

    @ExceptionHandler(VacacionInvalidaException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> invalida(VacacionInvalidaException e) {
        return ErroresApi.cuerpo(400, e.getMessage(), e.errores());
    }
}
