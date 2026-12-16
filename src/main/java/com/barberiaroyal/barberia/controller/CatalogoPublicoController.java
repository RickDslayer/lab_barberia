package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.service.CatalogoPublicoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Público", description = "Catálogo de servicios activos para reservar.")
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
