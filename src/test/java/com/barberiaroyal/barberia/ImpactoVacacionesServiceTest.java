package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.service.ImpactoVacacionesService;
import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ImpactoVacacionesServiceTest {
    @ParameterizedTest
    @ValueSource(longs = {0, 1, 3})
    void devuelveConteoDelRepositorioSinModificarCitas(long cantidad) {
        var citas = mock(CitasRepository.class);
        var inicio = LocalDate.of(2026,12,20);
        var fin = inicio.plusDays(7);
        when(citas.contarAfectadasPorVacaciones(17L,inicio,fin)).thenReturn(cantidad);

        assertEquals(cantidad,new ImpactoVacacionesService(citas).contar(17L,inicio,fin));
        verify(citas).contarAfectadasPorVacaciones(17L,inicio,fin);
        verifyNoMoreInteractions(citas);
    }
}
