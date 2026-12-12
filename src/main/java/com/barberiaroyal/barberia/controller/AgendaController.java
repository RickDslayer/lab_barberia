package com.barberiaroyal.barberia.controller;

import org.springframework.security.web.csrf.CsrfToken;
import com.barberiaroyal.barberia.dto.cita.ReprogramacionRequest;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import com.barberiaroyal.barberia.service.ReprogramacionService;
import org.springframework.web.bind.annotation.PathVariable;
import com.barberiaroyal.barberia.service.AgendaConsultaService;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import java.security.Principal;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import java.util.Map;

import java.util.List;

@RestController
public class AgendaController {

    private final AgendaConsultaService agendaConsultaService;
    private final ReprogramacionService reprogramacionService;

    public AgendaController(
            AgendaConsultaService agendaConsultaService,
            ReprogramacionService reprogramacionService) {

        this.agendaConsultaService = agendaConsultaService;
        this.reprogramacionService = reprogramacionService;
    }

    @GetMapping("/api/admin/citas")
    public List<Map<String, Object>> consultarAdmin(
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "10") int limite,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Long barberoId) {

        return agendaConsultaService.consultarAdmin(
                pagina, limite, estado, fecha, barberoId);
    }

    @GetMapping("/api/barbero/citas")
    public List<Map<String, Object>> consultarPropia(
            @RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "10") int limite,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            Principal principal) {

        String correo = principal.getName();

        return agendaConsultaService.consultarPropia(
                pagina, limite, estado, fecha, correo);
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

    // Obtener el token de seguridad CSRF.
    @GetMapping("/api/admin/citas/csrf")
    public CsrfToken obtenerCsrf(CsrfToken token) {
        return token;
    }
}
