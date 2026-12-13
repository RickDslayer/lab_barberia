package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.dto.cita.ReprogramacionRequest;
import com.barberiaroyal.barberia.service.AgendaConsultaService;
import com.barberiaroyal.barberia.service.CitaAdminService;
import com.barberiaroyal.barberia.service.ReprogramacionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
public class AgendaController {

    private final AgendaConsultaService agendaConsultaService;
    private final CitaAdminService citaAdminService;
    private final ReprogramacionService reprogramacionService;

    public AgendaController(
            AgendaConsultaService agendaConsultaService,
            CitaAdminService citaAdminService,
            ReprogramacionService reprogramacionService) {

        this.agendaConsultaService = agendaConsultaService;
        this.citaAdminService = citaAdminService;
        this.reprogramacionService = reprogramacionService;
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

    // D-04: Consultar horarios disponibles para reagendar.
    @GetMapping("/api/admin/citas/{id}/opciones")
    public List<Map<String, String>> consultarOpciones(
            @PathVariable("id") Long id,
            @RequestParam("fecha")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fecha) {

        return reprogramacionService.opciones(id, fecha);
    }

    // D-04: Guardar el nuevo horario de la cita.
    @PatchMapping("/api/admin/citas/{id}/horario")
    public Map<String, Object> reagendar(
            @PathVariable("id") Long id,
            @RequestBody ReprogramacionRequest request) {

        return reprogramacionService.reagendar(
                id,
                request.getFecha(),
                request.getHora(),
                request.getOriginal());
    }

    // Obtener el token CSRF para las peticiones del administrador.
    @GetMapping("/api/admin/csrf")
    public CsrfToken obtenerCsrf(CsrfToken token) {

        return token;
    }

    // Ruta usada por reagendamiento-admin.js para obtener el mismo token.
    @GetMapping("/api/admin/citas/csrf")
    public CsrfToken obtenerCsrfCitas(CsrfToken token) {

        return token;
    }
}
