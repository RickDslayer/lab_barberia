package com.barberiaroyal.barberia.config;

import com.barberiaroyal.barberia.controller.CatalogoPublicoController;
import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.repository.ServicioRepository;
import com.barberiaroyal.barberia.service.CatalogoPublicoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CatalogoPublicoController.class)
@Import({CatalogoPublicoService.class, ConfiguracionLocal.class})
@ActiveProfiles("test")
class CatalogoPublicoTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ServicioRepository repositorio;

    @Test
    void devuelveElCatalogoSinAutenticacion() throws Exception {
        when(repositorio.listarActivos()).thenReturn(List.of(
                new ServicioPublicoDTO(1L, "Corte", new BigDecimal("18000.25"), 30, null)));

        mvc.perform(get("/api/publico/servicios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].precio").value(18000.25))
                .andExpect(jsonPath("$[0].duracionMinutos").value(30))
                .andExpect(jsonPath("$[0].icono").value(nullValue()));
    }

    @Test
    void devuelveUnaListaVaciaSiNoHayServicios() throws Exception {
        when(repositorio.listarActivos()).thenReturn(List.of());

        mvc.perform(get("/api/publico/servicios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
