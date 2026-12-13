
package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.Map;

@Service
public class CitaPropiaService {

    private final CitasRepository citasRepository;

    public CitaPropiaService(CitasRepository citasRepository) {
        this.citasRepository = citasRepository;
    }

    @Transactional
    public Map<String, Object> completar(
            Principal principal, Long id) {

        // 1. Verificar que el usuario esté autenticado.
        if (principal == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "El usuario no ha iniciado sesión");
        }

        // 2. Obtener el correo del usuario autenticado.
        String correo = principal.getName();

        // 3. Buscar el ID del barbero.
        Long barberoId = citasRepository
                .buscarBarberoIdPorCorreo(correo);

        // 4. Verificar que tenga un perfil de barbero.
        if (barberoId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "El usuario no tiene un barbero asociado");
        }

        // 5. Intentar completar la cita.
        int filasAfectadas = citasRepository
                .completarCitaPropia(id, barberoId);

        // 6. Si se modificó una fila, devolver éxito.
        if (filasAfectadas == 1) {
            return Map.of(
                    "id", id,
                    "estado", "completada");
        }

        // 7. Comprobar si la cita pertenece al barbero.
        boolean existe = citasRepository
                .existsByIdAndBarberos_Id(id, barberoId);

        // 8. Una cita ajena o inexistente devuelve 404.
        if (!existe) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Cita no encontrada");
        }

        // 9. La cita existe, pero ya no se puede completar.
        throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "La cita ya no se puede completar");
    }
}