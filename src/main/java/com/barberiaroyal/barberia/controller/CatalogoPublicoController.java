package com.barberiaroyal.barberia.controller;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.service.CatalogoPublicoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class CatalogoPublicoController {

    private final CatalogoPublicoService catalogo;

    public CatalogoPublicoController(CatalogoPublicoService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/api/publico/servicios")
    public List<ServicioPublicoDTO> listarActivos() {
        return catalogo.listarActivos();
    }
}
