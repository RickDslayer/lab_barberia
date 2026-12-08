package com.barberiaroyal.barberia;

import java.time.Clock;
import java.time.ZoneId;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class BarberiaApplicationTests {
    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("barberia_test");

    @DynamicPropertySource
    static void conectar(DynamicPropertyRegistry propiedades) {
        propiedades.add("spring.datasource.url", mysql::getJdbcUrl);
        propiedades.add("spring.datasource.username", mysql::getUsername);
        propiedades.add("spring.datasource.password", mysql::getPassword);
    }

    @Test
    @Transactional
    @Sql("/datos/servicio_prueba.sql")
    void leeServicioMigradoEnMysql(@Autowired JdbcTemplate jdbc, @Autowired Flyway flyway,
                                   @Autowired Clock reloj) {
        assertThat(flyway.info().pending()).isEmpty();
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
        mvc.perform(get("/api/admin/citas")).andExpect(status().isForbidden());
    }
}
