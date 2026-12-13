package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.service.AgendaPropiaService;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AgendaPropiaServiceTest {

    // Simular el repositorio sin modificar MySQL.
    private final CitasRepository repository =
            mock(CitasRepository.class);

    @Test
    void verificarAntesDeMedianoche() {

        // 23:59 del 12 de diciembre en Bogotá.
        Clock reloj = Clock.fixed(
                Instant.parse("2026-12-13T04:59:00Z"),
                ZoneId.of("America/Bogota"));

        verificarFecha(
                reloj,
                LocalDate.of(2026, 12, 12));
    }

    @Test
    void verificarDespuesDeMedianoche() {

        // 00:00 del 13 de diciembre en Bogotá.
        Clock reloj = Clock.fixed(
                Instant.parse("2026-12-13T05:00:00Z"),
                ZoneId.of("America/Bogota"));

        verificarFecha(
                reloj,
                LocalDate.of(2026, 12, 13));
    }

    private void verificarFecha(
            Clock reloj,
            LocalDate fechaEsperada) {

        // Simular la identidad de Andrés.
        when(repository.buscarBarberoIdPorCorreo(
                "andres@example.com"))
                .thenReturn(2L);

        // Simular una agenda vacía.
        when(repository.buscarIdsAgendaPersonal(
                2L, "hoy", fechaEsperada, null, ""))
                .thenReturn(List.of());

        // Crear el servicio con el reloj fijo.
        AgendaPropiaService service =
                new AgendaPropiaService(repository, reloj);

        // Consultar la agenda personal.
        Map<String, Object> respuesta = service.listar(
                "andres@example.com",
                "hoy",
                null,
                null,
                1,
                1,
                1);

        // Comprobar la fecha devuelta.
        assertEquals(fechaEsperada, respuesta.get("hoy"));

        // Comprobar la fecha utilizada en las métricas.
        verify(repository).countByBarberos_IdAndFecha(
                2L, fechaEsperada);

        // Comprobar la fecha utilizada en la consulta.
        verify(repository).buscarIdsAgendaPersonal(
                2L, "hoy", fechaEsperada, null, "");

        System.out.println(
                "Fecha de Bogotá correcta: " + fechaEsperada);
    }
}