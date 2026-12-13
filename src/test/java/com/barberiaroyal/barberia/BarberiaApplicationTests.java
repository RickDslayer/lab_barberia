package com.barberiaroyal.barberia;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_TEST_PORT:3306}/barberia_test",
        "spring.datasource.username=${MYSQL_TEST_USER:barberia_test}",
        "spring.datasource.password=${MYSQL_TEST_PASSWORD}"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BarberiaApplicationTests {
    @Test
    @Transactional
    @Sql("/datos/servicio_prueba.sql")
    void leeServicioEnMysql(@Autowired JdbcTemplate jdbc,
                                   @Autowired Clock reloj) {
        assertThat(reloj.getZone()).isEqualTo(ZoneId.of("America/Bogota"));
        assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(), NOW())", Integer.class))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT duracion_minutos FROM servicios WHERE nombre = ?",
                Integer.class, "Corte de prueba")).isEqualTo(30);
    }

    @Test
    @Transactional
    @Sql("/datos/catalogo_publico.sql")
    void listaCatalogoPublicoEnMysql(@Autowired MockMvc mvc, @Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("UPDATE servicios SET activo = FALSE WHERE nombre NOT IN (?, ?)",
                "Corte de catálogo", "Barba de catálogo");
        long corteId = jdbc.queryForObject("SELECT id FROM servicios WHERE nombre = ?", Long.class, "Corte de catálogo");
        long barbaId = jdbc.queryForObject("SELECT id FROM servicios WHERE nombre = ?", Long.class, "Barba de catálogo");

        mvc.perform(get("/api/publico/servicios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].length()").value(5))
                .andExpect(jsonPath("$[0].id").value(is(corteId), Long.class))
                .andExpect(jsonPath("$[0].nombre").value("Corte de catálogo"))
                .andExpect(jsonPath("$[0].precio").value(18000.25))
                .andExpect(jsonPath("$[0].duracionMinutos").value(30))
                .andExpect(jsonPath("$[0].icono").value("comb"))
                .andExpect(jsonPath("$[1].id").value(is(barbaId), Long.class))
                .andExpect(jsonPath("$[1].duracionMinutos").value(45))
                .andExpect(jsonPath("$[1].icono").value(nullValue()));

        jdbc.update("UPDATE servicios SET activo = FALSE WHERE id IN (?, ?)", corteId, barbaId);
        mvc.perform(get("/api/publico/servicios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @Transactional
    @Sql("/datos/catalogo_publico.sql")
    void consultaDisponibilidadEnMysql(@Autowired MockMvc mvc, @Autowired JdbcTemplate jdbc) throws Exception {
        jdbc.update("UPDATE barberos SET activo = FALSE WHERE nombre NOT LIKE 'Barbero de catálogo %'");
        long corteId = jdbc.queryForObject("SELECT id FROM servicios WHERE nombre = ?", Long.class, "Corte de catálogo");
        long barbaId = jdbc.queryForObject("SELECT id FROM servicios WHERE nombre = ?", Long.class, "Barba de catálogo");
        jdbc.update("UPDATE horarios_barberos SET hora_fin = '12:00:00' WHERE barbero_id = @barbero_uno");
        jdbc.update("INSERT INTO horarios_barberos (barbero_id, dia_semana, hora_inicio, hora_fin) "
                + "VALUES (@barbero_uno, 1, '14:00:00', '24:00:00')");
        jdbc.update("UPDATE citas SET estado = 'cancelada' WHERE barbero_id = @barbero_dos");

        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07")
                        .param("servicioIds", String.valueOf(barbaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.inicio == '09:00' && @.barberos[0].nombre == 'Barbero de catálogo dos')]")
                        .isNotEmpty())
                .andExpect(jsonPath("$[?(@.inicio == '10:00' && @.barberos[1].nombre == 'Barbero de catálogo dos')]")
                        .isNotEmpty())
                .andExpect(jsonPath("$[?(@.inicio == '11:30' && @.barberos[0].nombre == 'Barbero de catálogo dos')]")
                        .isNotEmpty());

        mvc.perform(get("/api/publico/disponibilidad").param("fecha", "2030-01-07")
                        .param("servicioIds", String.valueOf(corteId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[-1].inicio").value("23:30"))
                .andExpect(jsonPath("$[-1].fin").value("24:00"));
    }

    @Test
    void sirveLasPantallasPublicas(@Autowired MockMvc mvc) throws Exception {
        for (String ruta : new String[]{"/", "/index.html", "/admin.html", "/barbero.html",
                "/js/ui.js", "/js/iconos.js", "/js/catalogo.js", "/css/styles.css"}) {
            mvc.perform(get(ruta)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/admin/citas")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/sesion")).andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void autenticaSoloEnElPanelCorrespondiente(@Autowired JdbcTemplate jdbc, @Autowired MockMvc mvc,
                                              @Autowired ObjectMapper json) throws Exception {
        jdbc.update("INSERT INTO barberos (id, nombre) VALUES (98761, 'Nombre actual')");
        jdbc.update("""
                INSERT INTO usuarios (id, correo, contrasena) VALUES
                (98761, 'barbero@example.test', 'clave-de-prueba'),
                (98762, 'admin@example.test', 'clave-de-prueba'),
                (98763, 'sin-vinculo@example.test', 'clave-de-prueba')
                """);
        jdbc.update("""
                INSERT INTO perfiles (id, nombre, rol, barbero_id) VALUES
                (98761, 'Nombre anterior', 'barbero', 98761),
                (98762, 'Administración', 'admin', NULL),
                (98763, 'Sin vínculo', 'barbero', NULL)
                """);

        mvc.perform(post("/api/sesion")).andExpect(status().isForbidden());
        for (String[] caso : new String[][]{
                {"barbero", "barbero", "incorrecta", "401"},
                {"barbero", "admin", "clave-de-prueba", "403"},
                {"sin-vinculo", "barbero", "clave-de-prueba", "403"},
                {"barbero", "barbero", "clave-de-prueba", "200", "Nombre actual"},
                {"admin", "admin", "clave-de-prueba", "200", "Administración"}
        }) {
            var inicio = mvc.perform(get("/api/sesion/csrf")).andReturn();
            var anterior = (MockHttpSession) inicio.getRequest().getSession(false);
            var token = json.readTree(inicio.getResponse().getContentAsString());
            var login = mvc.perform(post("/api/sesion").session(anterior)
                    .header(token.get("headerName").asText(), token.get("token").asText())
                    .contentType("application/json").content(json.writeValueAsString(java.util.Map.of(
                            "correo", caso[0] + "@example.test", "panel", caso[1], "contrasena", caso[2]))))
                    .andExpect(status().is(Integer.parseInt(caso[3])));
            if (caso.length == 5) {
                var resultado = login.andExpect(jsonPath("$.nombre").value(caso[4])).andReturn();
                var nueva = resultado.getRequest().getSession(false);
                assertThat(anterior.isInvalid()).isTrue();
                assertThat(nueva.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY))
                        .isNotNull();
                var activa = (MockHttpSession) nueva;
                mvc.perform(get("/api/sesion").session(activa))
                        .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value(caso[1]))
                        .andExpect(jsonPath("$.nombre").value(caso[4]));
                String ajena = "admin".equals(caso[1]) ? "/api/barbero/citas" : "/api/admin/citas";
                mvc.perform(get(ajena).session(activa)).andExpect(status().isForbidden());
                mvc.perform(delete("/api/sesion").session(activa)).andExpect(status().isForbidden());
                var csrf = mvc.perform(get("/api/sesion/csrf").session(activa)).andReturn();
                var claveCsrf = json.readTree(csrf.getResponse().getContentAsString());
                mvc.perform(delete("/api/sesion").session(activa)
                        .header(claveCsrf.get("headerName").asText(), claveCsrf.get("token").asText()))
                        .andExpect(status().isNoContent());
                assertThat(activa.isInvalid()).isTrue();
                mvc.perform(get("/api/sesion")).andExpect(status().isUnauthorized());
            }
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuarios WHERE id BETWEEN 98761 AND 98763 "
                + "AND ultimo_ingreso IS NOT NULL", Integer.class)).isEqualTo(2);
    }

    @Test
    void permisosServicios(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/api/admin/servicios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/servicios").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("barbero").roles("BARBERO")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/servicios").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    @Sql("/datos/catalogo_publico.sql")
    void reservaVariosServicios(@Autowired MockMvc mvc, @Autowired JdbcTemplate jdbc,
                                 @Autowired Clock reloj) throws Exception {
        var lunes = java.time.LocalDate.now(reloj).with(
                java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
        long barbero = jdbc.queryForObject("SELECT @barbero_uno", Long.class);
        long corte = jdbc.queryForObject("SELECT @corte_catalogo", Long.class);
        long barba = jdbc.queryForObject("SELECT @barba_catalogo", Long.class);
        String solicitud = """
                {"nombre":"Ana Pérez", "correo":" ANA@example.com ", "barberoId":%d,
                 "fecha":"%s", "hora":"13:00", "servicioIds":[%d,%d,%d]}
                """.formatted(barbero, lunes, barba, corte, barba);

        var peticion = post("/api/publico/citas")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .contentType("application/json").content(solicitud);
        mvc.perform(peticion)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.horaFin").value("14:15"))
                .andExpect(jsonPath("$.total").value(42000.75))
                .andExpect(jsonPath("$.servicios.length()").value(2))
                .andExpect(jsonPath("$.servicios[0].orden").value(1))
                .andExpect(jsonPath("$.servicios[0].nombre").value("Barba de catálogo"))
                .andExpect(jsonPath("$.correo").doesNotExist());

        mvc.perform(peticion)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("TURNO_OCUPADO"));
    }
}
