package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

@Service
public class CitaAdminService {

    private final CitasRepository citasRepository;

    public CitaAdminService(CitasRepository citasRepository) {
        this.citasRepository = citasRepository;
    }

    public Map<String, Object> cancelar(Long id) {

        // Intentamos cancelar la cita.
        int filasAfectadas = citasRepository.cancelarCita(id);

        // Si no se modificó ninguna fila.
        if (filasAfectadas == 0) {

            // Comprobamos si la cita existe.
            if (!citasRepository.existsById(id)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "La cita no existe"
                );
            }

            // La cita existe, pero su estado no permite cancelarla.
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La cita ya no se puede cancelar"
            );
        }

        // Construimos la respuesta de la cancelación.
        Map<String, Object> resultado = new HashMap<>();

        resultado.put("id", id);
        resultado.put("estado", "cancelada");

        return resultado;
    }
}