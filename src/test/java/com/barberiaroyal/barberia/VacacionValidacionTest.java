package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.vacacion.VacacionRequest;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import com.barberiaroyal.barberia.service.ValidacionVacaciones;
import java.time.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VacacionValidacionTest {
    private final LocalDate hoy = LocalDate.of(2026,12,13);
    private VacacionRequest validar(LocalDate inicio, LocalDate fin, String motivo) {
        return ValidacionVacaciones.validarSolicitud(new VacacionRequest(inicio,fin,motivo),hoy);
    }
    @Test void limitesInclusivos() {
        assertEquals(hoy, validar(hoy,hoy,null).fechaInicio());
        assertEquals(hoy.plusDays(425), validar(hoy.plusDays(365),hoy.plusDays(425),null).fechaFin());
        assertThrows(VacacionInvalidaException.class, () -> validar(hoy.minusDays(1),hoy,null));
        assertThrows(VacacionInvalidaException.class, () -> validar(hoy.plusDays(366),hoy.plusDays(366),null));
        assertThrows(VacacionInvalidaException.class, () -> validar(hoy,hoy.minusDays(1),null));
        assertThrows(VacacionInvalidaException.class, () -> validar(hoy,hoy.plusDays(61),null));
        assertThrows(VacacionInvalidaException.class, () -> validar(null,hoy,null));
        assertThrows(VacacionInvalidaException.class, () -> validar(hoy,null,null));
    }
    @Test void motivoNormalizadoYLongitudUnicode() {
        assertNull(validar(hoy,hoy,null).motivo());
        assertNull(validar(hoy,hoy,"  \t\n ").motivo());
        assertEquals("Viaje familiar", validar(hoy,hoy,"  Viaje   familiar ").motivo());
        assertEquals(120, validar(hoy,hoy,"a".repeat(120)).motivo().length());
        assertEquals("😀".repeat(120), validar(hoy,hoy,"😀".repeat(120)).motivo());
        var e = assertThrows(VacacionInvalidaException.class, () -> validar(hoy,hoy,"a".repeat(121)));
        assertTrue(e.errores().containsKey("motivo"));
    }
    @Test void medianocheUtcNoEsMedianocheBogota() {
        Clock reloj = Clock.fixed(Instant.parse("2026-12-14T02:00:00Z"),ZoneId.of("America/Bogota"));
        assertEquals(hoy,LocalDate.now(reloj));
        assertDoesNotThrow(() -> ValidacionVacaciones.validarSolicitud(new VacacionRequest(hoy,hoy,null),LocalDate.now(reloj)));
    }
}
