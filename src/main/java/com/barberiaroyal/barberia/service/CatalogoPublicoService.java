package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.repository.ServicioRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CatalogoPublicoService {

    private final ServicioRepository servicioRepository;

    public CatalogoPublicoService(ServicioRepository servicioRepository) {
        this.servicioRepository = servicioRepository;
    }

    public List<ServicioPublicoDTO> listarActivos() {
        return servicioRepository.listarActivos();
    }
}
