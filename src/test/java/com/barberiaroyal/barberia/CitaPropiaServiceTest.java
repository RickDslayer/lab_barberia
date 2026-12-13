package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.service.CitaPropiaService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CitaPropiaServiceTest {

    private final CitasRepository repository =
            mock(CitasRepository.class);

    private final CitaPropiaService service =
            new CitaPropiaService(repository);

    // Simular los dos usuarios autenticados.
    private final Principal andres =
            () -> "andres@example.com";

    private final Principal miguel =
            () -> "miguel@example.com";

    @Test
    void completarCitaPropia() {

        when(repository.buscarBarberoIdPorCorreo(
                andres.getName())).thenReturn(2L);

        when(repository.completarCitaPropia(5L, 2L))
                .thenReturn(1);

        Map<String, Object> respuesta =
                service.completar(andres, 5L);

        assertEquals(5L, respuesta.get("id"));
        assertEquals("completada", respuesta.get("estado"));

        verify(repository).completarCitaPropia(5L, 2L);

        System.out.println("Cita propia completada correctamente");
    }

    @Test
    void rechazarCitaAjena() {

        when(repository.buscarBarberoIdPorCorreo(
                andres.getName())).thenReturn(2L);

        when(repository.completarCitaPropia(14L, 2L))
                .thenReturn(0);

        when(repository.existsByIdAndBarberos_Id(14L, 2L))
                .thenReturn(false);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.completar(andres, 14L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());

        System.out.println("Cita ajena rechazada: 404");
    }

    @Test
    void rechazarCitaNoOperable() {

        when(repository.buscarBarberoIdPorCorreo(
                andres.getName())).thenReturn(2L);

        when(repository.completarCitaPropia(8L, 2L))
                .thenReturn(0);

        when(repository.existsByIdAndBarberos_Id(8L, 2L))
                .thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.completar(andres, 8L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        System.out.println("Cita no operable rechazada: 409");
    }

    @Test
    void completarCitaConSegundoBarbero() {

        when(repository.buscarBarberoIdPorCorreo(
                miguel.getName())).thenReturn(3L);

        when(repository.completarCitaPropia(14L, 3L))
                .thenReturn(1);

        Map<String, Object> respuesta =
                service.completar(miguel, 14L);

        assertEquals(14L, respuesta.get("id"));
        assertEquals("completada", respuesta.get("estado"));

        verify(repository).completarCitaPropia(14L, 3L);

        System.out.println("Miguel completó su propia cita");
    }

    @Test
    void rechazarUsuarioNoAutenticado() {

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.completar(null, 5L));

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                error.getStatusCode());

        verifyNoInteractions(repository);

        System.out.println("Usuario no autenticado: 401");
    }

    @Test
    void rechazarUsuarioSinPerfilBarbero() {

        when(repository.buscarBarberoIdPorCorreo(
                andres.getName())).thenReturn(null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.completar(andres, 5L));

        assertEquals(
                HttpStatus.FORBIDDEN,
                error.getStatusCode());

        verify(repository, never())
                .completarCitaPropia(anyLong(), anyLong());

        System.out.println("Usuario sin perfil de barbero: 403");
    }

    @Test
    void rechazarSegundaFinalizacion() {

        when(repository.buscarBarberoIdPorCorreo(
                andres.getName())).thenReturn(2L);

        // La primera actualización afecta una fila.
        // La segunda actualización no afecta ninguna.
        when(repository.completarCitaPropia(6L, 2L))
                .thenReturn(1, 0);

        when(repository.existsByIdAndBarberos_Id(6L, 2L))
                .thenReturn(true);

        Map<String, Object> respuesta =
                service.completar(andres, 6L);

        assertEquals("completada", respuesta.get("estado"));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.completar(andres, 6L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        verify(repository, times(2))
                .completarCitaPropia(6L, 2L);

        System.out.println("Segunda finalización rechazada: 409");
    }
}