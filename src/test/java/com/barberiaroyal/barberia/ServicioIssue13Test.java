package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.servicio.*;
import com.barberiaroyal.barberia.entity.Servicios;
import com.barberiaroyal.barberia.exception.ServicioConflictException;
import com.barberiaroyal.barberia.exception.ServicioNotFoundException;
import com.barberiaroyal.barberia.repository.*;
import com.barberiaroyal.barberia.service.ServicioService;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;
import java.sql.SQLException;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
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

    @Test void listaIncluidosLosInactivos() {
        var activo = new Servicios("Corte", BigDecimal.TEN, 30, null, true, null);
        var inactivo = new Servicios("Barba", BigDecimal.ZERO, 10, null, false, null);
        when(servicios.findAll(Sort.by("id"))).thenReturn(List.of(activo, inactivo));
        assertEquals(List.of("Corte", "Barba"), service.listar().stream().map(ServicioResponse::nombre).toList());
        assertFalse(service.listar().get(1).activo());
    }
    @Test void creaConDatosNormalizados() {
        when(servicios.saveAndFlush(any(Servicios.class))).thenAnswer(i -> i.getArgument(0));
        var respuesta = service.crear(dto("\u00a0Corte\u2003clásico\u202f"));
        assertEquals("Corte clásico", respuesta.nombre());
        assertEquals(new BigDecimal("25000.00"), respuesta.precio());
        assertEquals(45, respuesta.duracionMinutos());
        assertTrue(respuesta.activo());
        assertNull(respuesta.descripcion());
        verify(servicios).existsByNombreNormalizado("Corte clásico");
    }
    @Test void editaConservandoSuNombre() {
        var existente = new Servicios("Corte clásico", BigDecimal.TEN, 30, null, false, null);
        when(servicios.findById(7L)).thenReturn(Optional.of(existente));
        when(servicios.saveAndFlush(existente)).thenReturn(existente);
        var r = service.editar(7L, dto("Corte clásico"));
        assertEquals(45, r.duracionMinutos());
        assertEquals(new BigDecimal("25000.00"), r.precio());
        assertTrue(r.activo());
        verify(servicios).existsByNombreNormalizadoAndIdNot("Corte clásico", 7L);
    }
    @Test void editaRechazandoNombreDeOtro() {
        var existente = new Servicios("Anterior", BigDecimal.ONE, 30, null, true, null);
        when(servicios.findById(7L)).thenReturn(Optional.of(existente));
        when(servicios.existsByNombreNormalizadoAndIdNot("Corte clásico", 7L)).thenReturn(true);
        assertThrows(ServicioConflictException.class, () -> service.editar(7L, dto("Corte clásico")));
        assertEquals("Anterior", existente.getNombre());
        verify(servicios, never()).saveAndFlush(any());
    }
    @Test void activaYDesactivaSinEliminar() {
        var existente = new Servicios("Corte", BigDecimal.ONE, 30, null, true, null);
        when(servicios.findById(7L)).thenReturn(Optional.of(existente));
        when(servicios.saveAndFlush(existente)).thenReturn(existente);
        assertFalse(service.cambiarActivo(7L, new ServicioActivoRequest(false)).activo());
        assertFalse(service.cambiarActivo(7L, new ServicioActivoRequest(false)).activo());
        assertTrue(service.cambiarActivo(7L, new ServicioActivoRequest(true)).activo());
        verify(servicios, never()).delete(any());
    }
    @Test void eliminaSinReferencias() {
        var existente = new Servicios();
        when(servicios.findById(7L)).thenReturn(Optional.of(existente));
        service.eliminar(7L);
        verify(servicios).contarDetallesPorServicio(7L);
        verify(servicios).delete(existente);
        verify(servicios).flush();
    }
    @Test void inexistente() {
        assertThrows(ServicioNotFoundException.class, () -> service.editar(99L, dto("Corte")));
        assertThrows(ServicioNotFoundException.class, () -> service.cambiarActivo(99L, new ServicioActivoRequest(false)));
        assertThrows(ServicioNotFoundException.class, () -> service.eliminar(99L));
        verify(servicios, never()).delete(any());
    }
    @Test void convierteDuplicadoConcurrenteDeMysqlEnConflicto() {
        when(servicios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicado", new SQLException("duplicado", "23000", 1062)));
        assertThrows(ServicioConflictException.class, () -> service.crear(dto("Corte")));
    }
    @Test void convierteReferenciaConcurrenteDeMysqlEnConflicto() {
        when(servicios.findById(7L)).thenReturn(Optional.of(new Servicios()));
        doThrow(new DataIntegrityViolationException("referencia", new SQLException("referencia", "23000", 1451))).when(servicios).flush();
        assertThrows(ServicioConflictException.class, () -> service.eliminar(7L));
    }
    @Test void noDisfrazaOtrosErroresDeIntegridad() {
        when(servicios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("otro", new SQLException("otro", "23000", 1048)));
        assertThrows(DataIntegrityViolationException.class, () -> service.crear(dto("Corte")));
    }
    @Test void validaLimitesYCamposOpcionales() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (var valido : List.of(
                    new ServicioDTO("ABC", BigDecimal.ZERO, 5, null, null, true),
                    new ServicioDTO("a".repeat(60), new BigDecimal("10000000.00"), 240, "a".repeat(200), "cup", false))) {
                assertTrue(validator.validate(valido).isEmpty());
            }
            var invalido = new ServicioDTO("a".repeat(61), new BigDecimal("10000000.001"), 241, "a".repeat(201), "no", null);
            var campos = validator.validate(invalido).stream().map(v -> v.getPropertyPath().toString()).collect(java.util.stream.Collectors.toSet());
            assertEquals(java.util.Set.of("nombre", "precio", "duracionMinutos", "descripcion", "icono", "activo"), campos);
            assertFalse(validator.validate(new ServicioDTO("\u00a0\u2003", null, null, null, null, true)).isEmpty());
            assertFalse(validator.validate(new ServicioDTO("Corte", new BigDecimal("0.001"), 4, null, null, true)).isEmpty());
            var blancos = new ServicioDTO("Corte", BigDecimal.ZERO, 5, "\u00a0", "\u2003", true);
            assertNull(blancos.descripcion());
            assertNull(blancos.icono());
            assertFalse(validator.validate(new ServicioActivoRequest(null)).isEmpty());
        }
    }
}
