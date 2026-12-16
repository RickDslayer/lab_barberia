package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.service.DisponibilidadService;
import com.barberiaroyal.barberia.service.DisponibilidadService.Franja;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Tag(name = "Público", description = "Calendario y franjas libres para reservar.")
@RestController
public class DisponibilidadController {

    private final DisponibilidadService disponibilidad;

    public DisponibilidadController(DisponibilidadService disponibilidad) {
        this.disponibilidad = disponibilidad;
    }

    @GetMapping("/api/publico/calendario")
    public List<LocalDate> calendario(@RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth mes,
                                      @RequestParam(required = false) List<Long> servicioIds) {
        try {
            return disponibilidad.calendario(mes, servicioIds == null ? List.of() : servicioIds);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage(), error);
        }
    }

    @GetMapping("/api/publico/disponibilidad")
    public List<Franja> dia(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                            @RequestParam(required = false) List<Long> servicioIds) {
        try {
            return disponibilidad.dia(fecha, servicioIds == null ? List.of() : servicioIds);
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, error.getMessage(), error);
        }
    }
}
