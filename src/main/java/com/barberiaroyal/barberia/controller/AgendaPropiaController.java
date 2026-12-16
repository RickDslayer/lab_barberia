package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.service.AgendaPropiaService;
import org.springframework.web.bind.annotation.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.barberiaroyal.barberia.service.CitaPropiaService;

import java.security.Principal;
import java.time.LocalDate;
import java.util.Map;

@Tag(name = "Barbero · Citas", description = "Agenda propia del barbero autenticado.")
@RestController
@RequestMapping("/api/barbero/citas")
public class AgendaPropiaController {

    private final AgendaPropiaService agendaPropiaService;
    private final CitaPropiaService citaPropiaService;

    public AgendaPropiaController(
            AgendaPropiaService agendaPropiaService,
            CitaPropiaService citaPropiaService) {

        this.agendaPropiaService = agendaPropiaService;
        this.citaPropiaService = citaPropiaService;
    }

    @GetMapping
    public Map<String, Object> listar(

            @RequestParam(defaultValue = "hoy")
            String vista,

            @RequestParam(required = false)
            String texto,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha,

            @RequestParam(defaultValue = "1")
            int paginaPendientes,

            @RequestParam(defaultValue = "1")
            int paginaCompletadas,

            @RequestParam(defaultValue = "1")
            int paginaCanceladas,

            Principal principal) {

        // Comprobar que existe un usuario autenticado.
        if (principal == null) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "El usuario no ha iniciado sesión");
        }

        // Obtener el correo del barbero autenticado.
        String correo = principal.getName();

        // Consultar únicamente su agenda personal.
        return agendaPropiaService.listar(
                correo,
                vista,
                texto,
                fecha,
                paginaPendientes,
                paginaCompletadas,
                paginaCanceladas);
    }

    // D-06: Completar una cita del barbero autenticado.
    @PostMapping("/{id}/finalizacion")
    public Map<String, Object> completar(
            @PathVariable("id") Long id,
            Principal principal) {

        return citaPropiaService.completar(principal, id);
    }
}