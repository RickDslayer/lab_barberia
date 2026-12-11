package com.barberiaroyal.barberia.config;

import com.barberiaroyal.barberia.controller.DisponibilidadController;
import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Cita;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Jornada;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Vacacion;
import com.barberiaroyal.barberia.service.CatalogoPublicoService;
import com.barberiaroyal.barberia.service.DisponibilidadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DisponibilidadController.class)
@Import({DisponibilidadService.class, ConfiguracionLocal.class})
@ActiveProfiles("test")
class DisponibilidadTest {

    private static final LocalDate LUNES = LocalDate.of(2030, 1, 7);

    @Autowired MockMvc mvc;
    @MockitoBean DisponibilidadRepository repositorio;
    @MockitoBean CatalogoPublicoService catalogo;
    @MockitoBean Clock reloj;

    @BeforeEach
    void preparar() {
        when(reloj.getZone()).thenReturn(ZoneId.of("America/Bogota"));
        when(reloj.instant()).thenReturn(Instant.parse("2030-01-07T14:00:00Z"));
        when(catalogo.listarActivos()).thenReturn(List.of(
                new ServicioPublicoDTO(1L, "Corte", BigDecimal.TEN, 45, null),
                new ServicioPublicoDTO(2L, "Barba", BigDecimal.TEN, 30, null)));
        when(repositorio.jornadasActivas()).thenReturn(List.of(
                new Jornada(1, "Ana", 1, 9 * 3600, 12 * 3600),
                new Jornada(1, "Ana", 1, 14 * 3600, 18 * 3600),
                new Jornada(2, "Luis", 1, 9 * 3600, 10 * 3600),
                new Jornada(2, "Luis", 1, 14 * 3600, 24 * 3600),
                new Jornada(2, "Luis", 0, 9 * 3600, 18 * 3600)));
        when(repositorio.citasOcupadas(any(), any())).thenReturn(List.of(
                new Cita(1, LUNES, 9 * 3600, 9 * 3600 + 45 * 60)));
        when(repositorio.vacacionesAprobadas(any(), any())).thenReturn(List.of(
                new Vacacion(1, LUNES.plusWeeks(1), LUNES.plusWeeks(2)),
                new Vacacion(2, LUNES.plusWeeks(1), LUNES.plusWeeks(2))));
    }

    @Test
    void respetaCrucesYJornadasPartidas() throws Exception {
        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07").param("servicioIds", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.inicio == '09:00' || @.inicio == '09:30' || @.inicio == '11:30')]").isEmpty())
                .andExpect(jsonPath("$[0].inicio").value("10:00"))
                .andExpect(jsonPath("$[0].barberos[0].id").value(1))
                .andExpect(jsonPath("$[?(@.inicio == '14:00' && @.barberos[0].id == 1 && @.barberos[1].id == 2)]").isNotEmpty());
    }

    @Test
    void permiteExtremosDeCitasYFinAMedianocheConDuracionProvisional() throws Exception {
        when(repositorio.citasOcupadas(any(), any())).thenReturn(List.of(
                new Cita(1, LUNES, 10 * 3600, 10 * 3600 + 30 * 60)));
        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07").param("servicioIds", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.inicio == '09:30' && @.barberos[0].id == 1 && @.barberos[1].id == 2)]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.inicio == '10:00')]").isEmpty())
                .andExpect(jsonPath("$[?(@.inicio == '10:30' && @.barberos[0].id == 1)]").isNotEmpty())
                .andExpect(jsonPath("$[-1].inicio").value("23:30"))
                .andExpect(jsonPath("$[-1].fin").value("24:00"));
    }

    @Test
    void calendarioExcluyeDomingosYAmbosExtremosDeVacaciones() throws Exception {
        mvc.perform(get("/api/publico/calendario").param("mes", "2030-01").param("servicioIds", "1,2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").value("2030-01-07"))
                .andExpect(jsonPath("$[1]").value("2030-01-28"));

        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-13"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07").param("servicioIds", "1,2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.inicio == '14:00' && @.fin == '15:15')]").isNotEmpty());
    }

    @Test
    void rechazaServiciosDesconocidos() throws Exception {
        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07").param("servicioIds", "99"))
                .andExpect(status().isBadRequest());
    }
}
