package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.service.AgendaConsultaService;
import com.barberiaroyal.barberia.service.CitaAdminService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.web.csrf.CsrfToken;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
public class AgendaController {

    private final AgendaConsultaService agendaConsultaService;
    private final CitaAdminService citaAdminService;

    public AgendaController(
            AgendaConsultaService agendaConsultaService,
            CitaAdminService citaAdminService) {

        this.agendaConsultaService = agendaConsultaService;
        this.citaAdminService = citaAdminService;
    }

    // Tarea 2: Consultar el tablero administrativo.
    @GetMapping("/api/admin/citas")
    public Map<String, Object> consultarAdmin(

            @RequestParam(defaultValue = "todas") String grupo,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha,

            @RequestParam(required = false) String q,

            @RequestParam(defaultValue = "1") int pagina) {

        return agendaConsultaService.consultarTableroAdmin(
                grupo, fecha, q, pagina);
    }

    // Tarea 1: Consultar las citas propias del barbero.
    @GetMapping("/api/barbero/citas")
    public List<Map<String, Object>> consultarPropia(

            @RequestParam(defaultValue = "1") int pagina,

            @RequestParam(defaultValue = "10") int limite,

            @RequestParam(required = false) String estado,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha,

            Principal principal) {

        String correo = principal.getName();

        return agendaConsultaService.consultarPropia(
                pagina, limite, estado, fecha, correo);
    }

    // Tarea 3: Cancelar una cita por su ID.
    @PostMapping("/api/admin/citas/{id}/cancelacion")
    public Map<String, Object> cancelar(@PathVariable Long id) {

        return citaAdminService.cancelar(id);
    }

    // Obtener el token CSRF para las peticiones del administrador.
    @GetMapping("/api/admin/csrf")
    public CsrfToken obtenerCsrf(CsrfToken token) {

        return token;
    }
}