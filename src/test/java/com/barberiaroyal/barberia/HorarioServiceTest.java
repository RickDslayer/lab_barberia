package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.barbero.DiaHorarioRequest;
import com.barberiaroyal.barberia.dto.barbero.DiaHorarioRequest.Bloque;
import com.barberiaroyal.barberia.entity.Barberos;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.HorarioRepository;
import com.barberiaroyal.barberia.repository.HorarioRepository.Fila;
import com.barberiaroyal.barberia.service.HorarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HorarioServiceTest {
    private final BarberoRepository barberos = mock(BarberoRepository.class);
    private final HorarioRepository horarios = mock(HorarioRepository.class);
    private final HorarioService servicio = new HorarioService(barberos, horarios);
    private static final long ID = 10;
    private final Fila lunes1 = new Fila(1, 1, "09:00:00", "12:00:00", true);
    private final Fila lunes2 = new Fila(2, 1, "14:00:00", "18:00:00", true);
    private final Fila martes = new Fila(3, 2, "09:00:00", "19:00:00", false);
    private final Fila domingo = new Fila(4, 0, "09:00:00", "12:00:00", true);

    @BeforeEach void preparar() {
        when(barberos.bloquear(ID)).thenReturn(Optional.of(new Barberos("Prueba", null, true)));
        when(horarios.bloquearYLeer(ID)).thenReturn(List.of(domingo, lunes1, lunes2, martes));
    }
    private DiaHorarioRequest dia(int dia, boolean activo, Bloque... bloques) {
        return new DiaHorarioRequest(dia, activo, List.of(bloques));
    }
    private Bloque b(String inicio, String fin) { return new Bloque(inicio, fin); }
    private void sinEscrituras() {
        verify(horarios, never()).insertar(anyLong(), anyInt(), anyString(), anyString(), anyBoolean());
        verify(horarios, never()).actualizar(anyLong(), anyLong(), anyString(), anyBoolean());
        verify(horarios, never()).retirar(anyLong(), anyLong());
    }
    @Test void jornadaPartidaSinCambiosConservaIdsYDomingo() {
        var r = servicio.actualizar(ID, List.of(dia(1, true, b("09:00","12:00"), b("14:00","18:00"))));
        assertEquals(4, r.size());
        assertTrue(r.stream().anyMatch(h -> h.diaSemana() == 0));
        sinEscrituras();
    }
    @Test void modificaSoloFinDelBloqueYConservaOtrosDias() {
        servicio.actualizar(ID, List.of(dia(1, true, b("09:00","12:00"), b("14:00","24:00"))));
        verify(horarios).actualizar(2, ID, "24:00:00", true);
        verify(horarios, never()).retirar(anyLong(), anyLong());
        verify(horarios, never()).insertar(anyLong(), anyInt(), anyString(), anyString(), anyBoolean());
    }
    @Test void desactivarMantieneHoras() {
        servicio.actualizar(ID, List.of(dia(1, false, b("09:00","12:00"), b("14:00","18:00")),
                dia(2, true, b("09:00","19:00"))));
        verify(horarios).actualizar(1, ID, "12:00:00", false);
        verify(horarios).actualizar(2, ID, "18:00:00", false);
        verify(horarios).actualizar(3, ID, "19:00:00", true);
        verify(horarios, never()).retirar(anyLong(), anyLong());
    }
    @Test void invalidaSemanaAntesDeEscribir() {
        var invalidas = List.of(
                List.of(dia(0,true,b("09:00","12:00"))),
                List.of(dia(7,true,b("09:00","12:00"))),
                List.of(dia(1,true,b("09:00","12:00")), dia(1,true,b("14:00","18:00"))),
                List.of(dia(1,false,b("09:00","12:00"),b("14:00","18:00"))),
                List.of(dia(1,true,b("09:00","09:00"))),
                List.of(dia(1,true,b("18:00","09:00"))),
                List.of(dia(1,true,b("09:15","12:00"))),
                List.of(dia(1,true,b("09:00","24:30"))),
                List.of(dia(1,true,b("09:00","xx"))),
                List.of(dia(1,true,b("09:00","12:00"),b("11:30","18:00"))),
                List.of(dia(2,true,b("09:00","19:00")), dia(3,true,b("13:00","12:00"))),
                List.of(new DiaHorarioRequest(1,null,List.of(b("09:00","12:00")))),
                List.of(dia(1,true,b(null,"12:00"))));
        for (var solicitud : invalidas) {
            assertEquals(400, assertThrows(ResponseStatusException.class,
                    () -> servicio.actualizar(ID, solicitud)).getStatusCode().value());
        }
        sinEscrituras();
    }
    @Test void conservaBloqueHistoricoFueraDeCuadricula() {
        when(horarios.bloquearYLeer(ID)).thenReturn(List.of(
                new Fila(8, 1, "09:15:00", "12:15:00", true)));
        servicio.actualizar(ID, List.of(dia(1,true,b("09:15","12:15"))));
        sinEscrituras();
    }
    @Test void noEncuentraBarbero() {
        when(barberos.bloquear(ID)).thenReturn(Optional.empty());
        assertEquals(404, assertThrows(ResponseStatusException.class,
                () -> servicio.actualizar(ID, List.of())).getStatusCode().value());
        verifyNoInteractions(horarios);
    }
}
