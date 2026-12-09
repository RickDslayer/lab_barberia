package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.service.AgendaConsultaService;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import com.barberiaroyal.barberia.repository.AgendaProjection;
import java.security.Principal;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import java.util.Map;

import java.util.List;

@RestController
public class AgendaController {

    private final AgendaConsultaService agendaConsultaService;

    public AgendaController(AgendaConsultaService agendaConsultaService) {
        this.agendaConsultaService = agendaConsultaService;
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
}
