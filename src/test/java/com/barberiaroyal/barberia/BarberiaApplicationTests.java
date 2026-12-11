package com.barberiaroyal.barberia;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
    void sirveLasPantallasPublicas(@Autowired MockMvc mvc) throws Exception {
        for (String ruta : new String[]{"/", "/index.html", "/admin.html", "/barbero.html",
                "/js/ui.js", "/js/iconos.js", "/css/styles.css"}) {
            mvc.perform(get(ruta)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/admin/citas")).andExpect(status().isUnauthorized());
    }
    @Test
    void permisosServicios(@Autowired MockMvc mvc) throws Exception {
        mvc.perform(get("/api/admin/servicios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/servicios").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("barbero").roles("BARBERO")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/servicios").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }
}
