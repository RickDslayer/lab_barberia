package com.barberiaroyal.barberia;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.barberiaroyal.barberia.exception.ErroresApi;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// A-06: la transición conserva el histórico de las citas y la API responde errores coherentes.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_TEST_PORT:3306}/barberia_test",
        "spring.datasource.username=${MYSQL_TEST_USER:barberia_test}",
        "spring.datasource.password=${MYSQL_TEST_PASSWORD}"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@Sql("/datos/transicion.sql")
class TransicionTests {

    private static final String HISTORICO = """
            SELECT estado, observaciones, servicio_id, cliente_id, barbero_id, creado_en,
                   recordatorio_enviado_en, recordatorio_bloqueado_en,
                   TIMESTAMPDIFF(MINUTE, TIMESTAMP(fecha, hora_inicio), TIMESTAMP(fecha, hora_fin)) AS duracion
            FROM citas WHERE id = ?
            """;
    private static final String DETALLE = """
            SELECT servicio_id, orden, precio, duracion_minutos FROM cita_servicios
            WHERE cita_id = ? ORDER BY orden
            """;

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    private Map<String, Object> historico(long id) {
        return jdbc.queryForMap(HISTORICO, id);
    }

    private List<Map<String, Object>> detalle(long id) {
        return jdbc.queryForList(DETALLE, id);
    }

    @Test
    void elJuegoSinteticoCubreLosCuatroEstados() {
        assertThat(jdbc.queryForList("SELECT estado FROM citas WHERE id BETWEEN 96001 AND 96004 ORDER BY id",
                String.class)).containsExactly("pendiente", "confirmada", "completada", "cancelada");
        assertThat(detalle(96001)).hasSize(2);
        assertThat(detalle(96002)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT barbero_id) FROM citas WHERE id BETWEEN 96001 AND 96004",
                Integer.class)).isEqualTo(2);
    }

    @Test
    void reagendarConservaObservacionesInstantesYPrecios() throws Exception {
        for (long id : new long[]{96001, 96002}) {
            var antes = historico(id);
            var detalleAntes = detalle(id);
            String original = id == 96001 ? "\"inicio\":\"09:00:00\",\"fin\":\"10:15:00\""
                    : "\"inicio\":\"11:00:00\",\"fin\":\"11:45:00\"";
            String hora = id == 96001 ? "14:00" : "16:00";

            mvc.perform(patch("/api/admin/citas/" + id + "/horario")
                            .with(user("admin").roles("ADMIN")).with(csrf())
                            .contentType("application/json")
                            .content("{\"fecha\":\"2030-01-09\",\"hora\":\"" + hora
                                    + "\",\"original\":{\"fecha\":\"2030-01-07\"," + original + "}}"))
                    .andExpect(status().isOk());

            assertThat(jdbc.queryForMap("SELECT fecha, hora_inicio FROM citas WHERE id = ?", id).toString())
                    .contains("2030-01-09", hora);
            assertThat(historico(id)).isEqualTo(antes);
            assertThat(detalle(id)).isEqualTo(detalleAntes);
        }
    }

    @Test
    void completarConservaObservacionesInstantesYPrecios() throws Exception {
        var antes = historico(96001);
        var detalleAntes = detalle(96001);

        mvc.perform(post("/api/barbero/citas/96001/finalizacion")
                        .with(user("uno.transicion@example.test").roles("BARBERO")).with(csrf()))
                .andExpect(status().isOk());

        var despues = historico(96001);
        assertThat(despues.get("estado")).isEqualTo("completada");
        antes.remove("estado");
        despues.remove("estado");
        assertThat(despues).isEqualTo(antes);
        assertThat(detalle(96001)).isEqualTo(detalleAntes);
    }

    @Test
    void losErroresDeLaApiTienenElMismoFormato() throws Exception {
        mvc.perform(get("/api/admin/citas"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.codigo").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        mvc.perform(get("/api/admin/citas").with(user("uno.transicion@example.test").roles("BARBERO")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("FORBIDDEN"));
        // Cita ajena: el barbero dos no puede completar la del barbero uno.
        mvc.perform(post("/api/barbero/citas/96001/finalizacion")
                        .with(user("dos.transicion@example.test").roles("BARBERO")).with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NOT_FOUND"))
                .andExpect(jsonPath("$.mensaje").value("Cita no encontrada"));
        mvc.perform(post("/api/barbero/citas/96004/finalizacion")
                        .with(user("dos.transicion@example.test").roles("BARBERO")).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICT"))
                .andExpect(jsonPath("$.errores").isMap());
        mvc.perform(patch("/api/admin/citas/96001/horario")
                        .with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType("application/json").content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("BAD_REQUEST"));
        mvc.perform(get("/api/admin/citas").param("pagina", "uno").with(user("admin").roles("ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.pagina").exists());
        mvc.perform(post("/api/admin/barberos/96001/acceso")
                        .with(user("admin").roles("ADMIN")).with(csrf())
                        .contentType("application/json").content("{\"correo\":\"x\",\"contrasena\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.correo").value("Escribe un correo válido de hasta 100 caracteres."))
                .andExpect(jsonPath("$.errores.contrasena").value("La contraseña debe tener entre 8 y 128 caracteres."));
    }

    @Test
    void losAvisosDeLosTriggersSeRespondenComoConflicto() {
        var aviso = new UncategorizedSQLException("INSERT INTO citas", "INSERT INTO citas",
                new SQLException("El barbero ya tiene una cita en ese horario. Elige otra hora.", "45000"));
        var respuesta = new ErroresApi().datos(aviso);
        assertThat(respuesta.getStatusCode().value()).isEqualTo(409);
        assertThat(respuesta.getBody()).isEqualTo(ErroresApi.cuerpo(409,
                "El barbero ya tiene una cita en ese horario. Elige otra hora.", Map.of()));
    }

    // Las pantallas solo consumen la API local; la única dependencia externa son las fuentes, sin bloquear el render.
    @Test
    void lasPantallasSoloConsumenLaApiLocal() throws IOException {
        Path estaticos = Path.of("src/main/resources/static");
        Pattern externa = Pattern.compile("(fetch|XMLHttpRequest|EventSource|WebSocket)\\s*\\(\\s*[`'\"](https?:)?//");
        Pattern heredado = Pattern.compile("(?i)supabase|citas\\.json|localhost:3000|require\\(");
        try (Stream<Path> archivos = Files.walk(estaticos.resolve("js"))) {
            for (Path js : archivos.filter(p -> p.toString().endsWith(".js")).toList()) {
                String codigo = Files.readString(js);
                assertThat(externa.matcher(codigo).find()).as("petición externa en %s", js).isFalse();
                assertThat(heredado.matcher(codigo).find()).as("dependencia heredada en %s", js).isFalse();
            }
        }
        for (String pagina : new String[]{"index.html", "admin.html", "barbero.html"}) {
            String html = Files.readString(estaticos.resolve(pagina));
            assertThat(html).doesNotContainPattern("<script[^>]+src=\"(https?:)?//");
            assertThat(Pattern.compile("(?:href|src)=\"(https?://[^\"]+)\"").matcher(html).results()
                    .map(m -> m.group(1))
                    .allMatch(url -> url.startsWith("https://fonts.googleapis.com")
                            || url.startsWith("https://fonts.gstatic.com")))
                    .as("solo fuentes externas en %s", pagina).isTrue();
            assertThat(html).contains("rel=\"stylesheet\" media=\"print\" onload=\"this.media='all'\"");
            assertThat(html).contains("<script src=\"js/api.js\"></script>");
        }
    }
}
