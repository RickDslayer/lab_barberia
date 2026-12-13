package com.barberiaroyal.barberia.config;

import com.barberiaroyal.barberia.controller.ServicioController;
import com.barberiaroyal.barberia.dto.servicio.ServicioDTO;
import com.barberiaroyal.barberia.dto.servicio.ServicioActivoRequest;
import com.barberiaroyal.barberia.dto.servicio.ServicioResponse;
import com.barberiaroyal.barberia.exception.ServicioConflictException;
import com.barberiaroyal.barberia.exception.ServicioNotFoundException;
import com.barberiaroyal.barberia.service.ServicioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.util.List;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ServicioController.class)
@Import(ConfiguracionLocal.class)
@ActiveProfiles("test")
class ServicioHttpTest {
    private static final String RUTA = "/api/admin/servicios";
    private static final String JSON = """
            {"nombre":"Corte clásico","precio":25000.00,"duracionMinutos":45,"descripcion":null,"icono":"scissors","activo":true}
            """;
    private final ServicioResponse corte = new ServicioResponse(7L, "Corte clásico", new BigDecimal("25000.00"), 45, null, true, "scissors");
    @Autowired MockMvc mvc;
    @MockitoBean ServicioService servicio;

    @Test void listaYPermisos() throws Exception {
        when(servicio.listar()).thenReturn(List.of(corte));
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"));
        mvc.perform(get(RUTA).with(user("barbero").roles("BARBERO"))).andExpect(status().isForbidden());
        mvc.perform(get(RUTA).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].duracionMinutos").value(45)).andExpect(jsonPath("$[0].activo").value(true));
        verify(servicio, times(1)).listar();
    }
    @Test void altaCreadaConLocation() throws Exception {
        when(servicio.crear(any(ServicioDTO.class))).thenReturn(corte);
        mvc.perform(post(RUTA).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(JSON))
                .andExpect(status().isCreated()).andExpect(header().string("Location", RUTA + "/7"))
                .andExpect(jsonPath("$.id").value(7)).andExpect(jsonPath("$.precio").value(25000.00));
    }
    @Test void editaCambiaEstadoYElimina() throws Exception {
        when(servicio.editar(eq(7L), any(ServicioDTO.class))).thenReturn(corte);
        when(servicio.cambiarActivo(eq(7L), any(ServicioActivoRequest.class))).thenReturn(new ServicioResponse(7L, corte.nombre(), corte.precio(), 45, null, false, "scissors"));
        mvc.perform(put(RUTA + "/7").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(JSON))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7));
        mvc.perform(patch(RUTA + "/7/activo").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"activo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
        mvc.perform(delete(RUTA + "/7").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(servicio).eliminar(7L);
    }
    @Test void validaCamposYRechazaDuracionDecimal() throws Exception {
        mvc.perform(post(RUTA).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json")
                        .content("{\"nombre\":\"x\",\"precio\":-1,\"duracionMinutos\":241,\"icono\":\"fake\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.errores.nombre").exists()).andExpect(jsonPath("$.errores.precio").exists())
                .andExpect(jsonPath("$.errores.duracionMinutos").exists()).andExpect(jsonPath("$.errores.icono").exists())
                .andExpect(jsonPath("$.errores.activo").exists());
        mvc.perform(put(RUTA + "/7").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json")
                        .content(JSON.replace("\"duracionMinutos\":45", "\"duracionMinutos\":45.5")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.duracionMinutos").exists());
        mvc.perform(patch(RUTA + "/7/activo").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.activo").exists());
        verifyNoInteractions(servicio);
    }
    @Test void conflictosYNoEncontrado() throws Exception {
        when(servicio.crear(any())).thenThrow(new ServicioConflictException("nombre", "Nombre en uso"));
        when(servicio.editar(eq(99L), any())).thenThrow(new ServicioNotFoundException("No encontrado"));
        doThrow(new ServicioConflictException("id", "Puedes desactivarlo")).when(servicio).eliminar(7L);
        mvc.perform(post(RUTA).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(JSON))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errores.nombre").value("Nombre en uso"));
        mvc.perform(put(RUTA + "/99").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(JSON))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errores.id").exists());
        mvc.perform(delete(RUTA + "/7").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errores.id").exists());
    }
    @Test void mutacionesExigenRolYCsrf() throws Exception {
        mvc.perform(post(RUTA).with(user("admin").roles("ADMIN")).contentType("application/json").content(JSON)).andExpect(status().isForbidden());
        mvc.perform(post(RUTA).with(csrf()).contentType("application/json").content(JSON)).andExpect(status().isUnauthorized());
        mvc.perform(put(RUTA + "/7").with(user("barbero").roles("BARBERO")).with(csrf()).contentType("application/json").content(JSON)).andExpect(status().isForbidden());
        mvc.perform(patch(RUTA + "/7/activo").with(user("barbero").roles("BARBERO")).with(csrf()).contentType("application/json").content("{\"activo\":true}")).andExpect(status().isForbidden());
        mvc.perform(delete(RUTA + "/7").with(user("barbero").roles("BARBERO")).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }
    @Test void conservaPrecioExactoImportadoYValidaEntradaDecimalTextual() throws Exception {
        var importado = new ServicioResponse(9L, "Importado", new BigDecimal("9999999.000000000001"), 30, null, true, null);
        when(servicio.listar()).thenReturn(List.of(importado));
        mvc.perform(get(RUTA).with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].precioExacto").value("9999999.000000000001"));
        when(servicio.crear(any(ServicioDTO.class))).thenReturn(corte);
        mvc.perform(post(RUTA).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json")
                        .content(JSON.replace("25000.00", "\"25000.00\"")))
                .andExpect(status().isCreated());
        mvc.perform(put(RUTA + "/9").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json")
                        .content(JSON.replace("25000.00", "\"9999999.000000000001\"")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.precio").exists());
        verify(servicio, never()).editar(eq(9L), any());
    }
}
