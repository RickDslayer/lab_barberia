package com.barberiaroyal.barberia.config;

import com.barberiaroyal.barberia.controller.AgendaPropiaController;
import com.barberiaroyal.barberia.controller.CatalogoPublicoController;
import com.barberiaroyal.barberia.controller.ServicioController;
import com.barberiaroyal.barberia.service.AgendaPropiaService;
import com.barberiaroyal.barberia.service.CatalogoPublicoService;
import com.barberiaroyal.barberia.service.CitaPropiaService;
import com.barberiaroyal.barberia.service.ServicioService;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.core.properties.SwaggerUiConfigProperties;
import org.springdoc.core.properties.SwaggerUiOAuthProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springdoc.webmvc.ui.SwaggerConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Reglas de seguridad reales y springdoc encendido (como con BARBERIA_SWAGGER=true), sin MySQL.
@WebMvcTest(controllers = {ServicioController.class, CatalogoPublicoController.class, AgendaPropiaController.class},
        properties = {"springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"})
@Import({ConfiguracionLocal.class, ConfiguracionOpenApi.class})
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class, SwaggerConfig.class, SwaggerUiConfigProperties.class,
        SwaggerUiOAuthProperties.class})
@ActiveProfiles("test")
class SwaggerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ServicioService servicios;
    @MockitoBean CatalogoPublicoService catalogo;
    @MockitoBean AgendaPropiaService agenda;
    @MockitoBean CitaPropiaService citas;

    @Test
    void publicaLaEspecificacionSinToken() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Barbería Royal API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerJwt.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerJwt.bearerFormat").value("JWT"))
                // Rutas protegidas con candado; las públicas, sin él.
                .andExpect(jsonPath("$.paths['/api/admin/servicios'].get.security[0].bearerJwt").isArray())
                .andExpect(jsonPath("$.paths['/api/admin/servicios/{id}'].delete.security[0].bearerJwt").isArray())
                .andExpect(jsonPath("$.paths['/api/barbero/citas'].get.security[0].bearerJwt").isArray())
                .andExpect(jsonPath("$.paths['/api/publico/servicios'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/admin/servicios'].get.tags[0]").value("Admin · Servicios"))
                .andExpect(jsonPath("$.tags[*].name").value(hasItem("Público")));
    }

    @Test
    void sirveSwaggerUiSinToken() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
    }

    @Test
    void laApiSigueProtegida() throws Exception {
        mvc.perform(get("/api/admin/servicios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/barbero/citas")).andExpect(status().isUnauthorized());
    }
}
