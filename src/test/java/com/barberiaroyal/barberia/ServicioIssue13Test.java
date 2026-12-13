package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.servicio.*;
import com.barberiaroyal.barberia.entity.Servicios;
import com.barberiaroyal.barberia.exception.ServicioConflictException;
import com.barberiaroyal.barberia.repository.*;
import com.barberiaroyal.barberia.service.ServicioService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServicioIssue13Test {
    private final ServicioRepository servicios = mock(ServicioRepository.class);
    private final CitasRepository citas = mock(CitasRepository.class);
    private final ServicioService service = new ServicioService(servicios, citas);
    private ServicioDTO dto(String nombre) {
        return new ServicioDTO(nombre, new BigDecimal("25000.00"), 45, null, "scissors", true);
    }
    @Test void normalizaNombre() { assertEquals("Corte clásico", dto("  Corte   clásico ").nombre()); }
    @Test void rechazaDuplicado() {
        when(servicios.existsByNombreNormalizado("Corte clásico")).thenReturn(true);
        assertThrows(ServicioConflictException.class, () -> service.crear(dto("Corte clásico")));
        verify(servicios, never()).saveAndFlush(any());
    }
    @Test void protegeServicioSecundario() {
        when(servicios.findById(2L)).thenReturn(Optional.of(new Servicios()));
        when(servicios.contarDetallesPorServicio(2L)).thenReturn(1L);
        assertThrows(ServicioConflictException.class, () -> service.eliminar(2L));
        verify(servicios, never()).delete(any());
    }
    @Test void protegeServicioPrincipal() {
        when(servicios.findById(1L)).thenReturn(Optional.of(new Servicios()));
        when(citas.existsByServicio_Id(1L)).thenReturn(true);
        assertThrows(ServicioConflictException.class, () -> service.eliminar(1L));
        verify(servicios, never()).delete(any());
    }
    @Test void validaDto() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var invalid = new ServicioDTO("x", new BigDecimal("-1"), 300, null, "fake", null);
            assertEquals(5, factory.getValidator().validate(invalid).size());
        }
    }
}
