package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.dto.cita.ComprobanteDto;
import com.barberiaroyal.barberia.dto.cita.ReservaRequest;
import com.barberiaroyal.barberia.service.ReservaService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReservaController {
    private final ReservaService reservas;

    public ReservaController(ReservaService reservas) {
        this.reservas = reservas;
    }

    @PostMapping("/api/publico/citas")
    @ResponseStatus(HttpStatus.CREATED)
    public ComprobanteDto crear(@RequestBody ReservaRequest solicitud) {
        return reservas.crear(solicitud);
    }
}
