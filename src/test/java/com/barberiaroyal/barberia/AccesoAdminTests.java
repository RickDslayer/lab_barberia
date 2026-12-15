package com.barberiaroyal.barberia;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.barberiaroyal.barberia.service.AccesoAdminService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_TEST_PORT:3306}/barberia_test",
        "spring.datasource.username=${MYSQL_TEST_USER:barberia_test}",
        "spring.datasource.password=${MYSQL_TEST_PASSWORD}"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccesoAdminTests {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder encoder;

    // Hash fijo de "clave-inicial": sirve para comprobar que otra cuenta no cambió.
    private static final String INICIAL = TokensPrueba.hash("clave-inicial");

    private void barberos() {
        jdbc.update("""
                INSERT INTO barberos (id, nombre) VALUES
                (97101, 'Sin Cuenta'), (97102, 'Importado'), (97103, 'Sin Ingreso'), (97104, 'Con Ingreso')
                """);
        jdbc.update("""
                INSERT INTO usuarios (id, correo, contrasena, ultimo_ingreso) VALUES
                (97102, NULL, NULL, NULL),
                (97103, 'sin.ingreso@example.test', ?, NULL),
                (97104, 'con.ingreso@example.test', ?, '2026-01-02 15:00:00'),
                (97105, 'admin.accesos@example.test', ?, NULL)
                """, INICIAL, INICIAL, TokensPrueba.hash("clave-admin-1"));
        jdbc.update("""
                INSERT INTO perfiles (id, nombre, rol, barbero_id, uuid_origen) VALUES
                (97102, 'Importado', 'barbero', 97102, '7a0f1c52-9d0e-4a55-9a10-000000097102'),
                (97103, 'Sin Ingreso', 'barbero', 97103, NULL),
                (97104, 'Con Ingreso', 'barbero', 97104, NULL),
                (97105, 'Admin Accesos', 'admin', NULL, NULL)
                """);
    }

    private MockHttpServletRequestBuilder comoAdmin(MockHttpServletRequestBuilder peticion) {
        return peticion.with(user("admin").roles("ADMIN"));
    }

    private String cuerpo(Object datos) throws Exception {
        return json.writeValueAsString(datos);
    }

    @Test
    @Transactional
    void listaYDistingueElEstadoDeCadaCuenta() throws Exception {
        barberos();
        mvc.perform(get("/api/admin/accesos").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.barberoId == 97101)].estado").value("sin_cuenta"))
                .andExpect(jsonPath("$[?(@.barberoId == 97102)].estado").value("pendiente"))
                .andExpect(jsonPath("$[?(@.barberoId == 97103)].estado").value("sin_ingreso"))
                .andExpect(jsonPath("$[?(@.barberoId == 97103)].correo").value("sin.ingreso@example.test"))
                .andExpect(jsonPath("$[?(@.barberoId == 97104)].estado").value("activa"));
    }

    @Test
    @Transactional
    void soloElAdministradorGestionaAccesos() throws Exception {
        mvc.perform(get("/api/admin/accesos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/accesos").with(user("barbero").roles("BARBERO")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/barberos/97101/acceso").with(TokensPrueba.bearer("no.es.un-jwt"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized()); // token inválido
    }

    @Test
    @Transactional
    void creaUnaCuentaNuevaYElBarberoPuedeEntrar() throws Exception {
        barberos();
        mvc.perform(comoAdmin(post("/api/admin/barberos/97101/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "  Nuevo.Barbero@Example.test ", "contrasena", "clave-nueva-1"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.correo").value("nuevo.barbero@example.test"))
                .andExpect(jsonPath("$.estado").value("sin_ingreso"));

        assertThat(jdbc.queryForMap("""
                SELECT u.correo, u.contrasena, p.rol, p.nombre FROM perfiles p JOIN usuarios u ON u.id = p.id
                WHERE p.barbero_id = 97101
                """)).containsEntry("correo", "nuevo.barbero@example.test")
                .containsEntry("rol", "barbero")
                .containsEntry("nombre", "Sin Cuenta");
        // Se guarda el hash BCrypt, nunca la contraseña escrita.
        String guardada = jdbc.queryForObject("SELECT contrasena FROM usuarios u JOIN perfiles p ON p.id = u.id "
                + "WHERE p.barbero_id = 97101", String.class);
        assertThat(guardada).startsWith("$2a$").hasSize(60).doesNotContain("clave-nueva-1");
        assertThat(encoder.matches("clave-nueva-1", guardada)).isTrue();

        mvc.perform(post("/api/sesion").contentType("application/json")
                        .content(cuerpo(Map.of("correo", "nuevo.barbero@example.test",
                                "contrasena", "clave-nueva-1", "panel", "barbero"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil.barberoId").value(97101));
    }

    @Test
    @Transactional
    void completaUnPerfilImportadoSinCrearOtro() throws Exception {
        barberos();
        mvc.perform(comoAdmin(post("/api/admin/barberos/97102/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "importado@example.test", "contrasena", "clave-importado"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("sin_ingreso"));
        assertThat(jdbc.queryForObject("SELECT correo FROM usuarios WHERE id = 97102", String.class))
                .isEqualTo("importado@example.test");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM perfiles WHERE barbero_id = 97102", Integer.class))
                .isEqualTo(1);
    }

    @Test
    @Transactional
    void rechazaCorreoOcupadoYBarberoYaEnlazado() throws Exception {
        barberos();
        int usuarios = jdbc.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class);

        mvc.perform(comoAdmin(post("/api/admin/barberos/97101/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "SIN.INGRESO@example.test", "contrasena", "clave-nueva-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El correo ya está asignado a otra cuenta."));
        mvc.perform(comoAdmin(post("/api/admin/barberos/97103/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "otro@example.test", "contrasena", "clave-nueva-1"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value("El barbero ya tiene una cuenta de acceso."));
        mvc.perform(comoAdmin(post("/api/admin/barberos/1234567/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "otro@example.test", "contrasena", "clave-nueva-1"))))
                .andExpect(status().isNotFound());
        mvc.perform(comoAdmin(post("/api/admin/barberos/97101/acceso"))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "no-es-correo", "contrasena", "corta"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.correo").exists())
                .andExpect(jsonPath("$.errores.contrasena").exists());

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class)).isEqualTo(usuarios);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM perfiles WHERE barbero_id = 97101", Integer.class))
                .isZero();
    }

    @Test
    @Transactional
    void cambiaSoloLaContrasenaDeLaCuentaEnlazada() throws Exception {
        barberos();
        mvc.perform(comoAdmin(put("/api/admin/barberos/97103/acceso/contrasena"))
                        .contentType("application/json").content(cuerpo(Map.of("contrasena", "clave-cambiada"))))
                .andExpect(status().isNoContent());
        var cambiada = jdbc.queryForMap("SELECT correo, contrasena FROM usuarios WHERE id = 97103");
        assertThat(cambiada).containsEntry("correo", "sin.ingreso@example.test");
        assertThat(encoder.matches("clave-cambiada", (String) cambiada.get("contrasena"))).isTrue();
        assertThat(jdbc.queryForObject("SELECT contrasena FROM usuarios WHERE id = 97104", String.class))
                .isEqualTo(INICIAL);

        // BCrypt solo usa 72 bytes: una contraseña más larga se rechaza en lugar de recortarla.
        mvc.perform(comoAdmin(put("/api/admin/barberos/97103/acceso/contrasena"))
                        .contentType("application/json").content(cuerpo(Map.of("contrasena", "ñ".repeat(40)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("La contraseña debe tener entre 8 y 72 caracteres."));

        for (long sinCuenta : new long[]{97101, 97102}) {
            mvc.perform(comoAdmin(put("/api/admin/barberos/" + sinCuenta + "/acceso/contrasena"))
                            .contentType("application/json").content(cuerpo(Map.of("contrasena", "clave-cambiada"))))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    @Transactional
    void elAdministradorConservaSuSesion() throws Exception {
        barberos();
        String admin = TokensPrueba.iniciar(mvc, json, "admin.accesos@example.test", "clave-admin-1", "admin");

        mvc.perform(post("/api/admin/barberos/97101/acceso").with(TokensPrueba.bearer(admin))
                        .contentType("application/json")
                        .content(cuerpo(Map.of("correo", "alta.sesion@example.test", "contrasena", "clave-nueva-1"))))
                .andExpect(status().isCreated());
        mvc.perform(put("/api/admin/barberos/97101/acceso/contrasena").with(TokensPrueba.bearer(admin))
                        .contentType("application/json").content(cuerpo(Map.of("contrasena", "clave-nueva-2"))))
                .andExpect(status().isNoContent());

        // El token del administrador sigue siendo válido después de dar de alta otra cuenta.
        mvc.perform(get("/api/sesion").with(TokensPrueba.bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("admin"))
                .andExpect(jsonPath("$.usuarioId").value(97105));
        // Y el barbero entra con la contraseña nueva, no con la anterior.
        TokensPrueba.iniciar(mvc, json, "alta.sesion@example.test", "clave-nueva-2", "barbero");
        mvc.perform(post("/api/sesion").contentType("application/json")
                        .content(cuerpo(Map.of("correo", "alta.sesion@example.test",
                                "contrasena", "clave-nueva-1", "panel", "barbero"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Transactional
    void cifraAlArrancarLasContrasenasQueSeGuardaronEnTextoPlano(@Autowired MigracionClaves migracion)
            throws Exception {
        jdbc.update("INSERT INTO usuarios (id, correo, contrasena) VALUES (97106, 'antigua@example.test', 'clave-antigua')");
        jdbc.update("INSERT INTO perfiles (id, nombre, rol) VALUES (97106, 'Admin Antiguo', 'admin')");
        jdbc.update("INSERT INTO usuarios (id, correo, contrasena) VALUES (97107, 'ya.cifrada@example.test', ?)", INICIAL);

        migracion.run(null);
        String hash = jdbc.queryForObject("SELECT contrasena FROM usuarios WHERE id = 97106", String.class);
        assertThat(hash).startsWith("$2").hasSize(60);
        assertThat(encoder.matches("clave-antigua", hash)).isTrue();
        assertThat(jdbc.queryForObject("SELECT contrasena FROM usuarios WHERE id = 97107", String.class))
                .isEqualTo(INICIAL);
        // Repetirla no cambia nada: ya no quedan contraseñas en texto plano.
        migracion.run(null);
        assertThat(jdbc.queryForObject("SELECT contrasena FROM usuarios WHERE id = 97106", String.class))
                .isEqualTo(hash);
        // La cuenta sigue entrando con la misma contraseña.
        TokensPrueba.iniciar(mvc, json, "antigua@example.test", "clave-antigua", "admin");
    }

    // Sin @Transactional: cada alta confirma en MySQL y compite de verdad por el bloqueo del barbero.
    @Test
    void dosAltasSimultaneasNoDuplicanLaCuenta(@Autowired AccesoAdminService servicio) throws Exception {
        jdbc.update("INSERT INTO barberos (id, nombre) VALUES (97199, 'Concurrente')");
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch salida = new CountDownLatch(1);
            List<Future<HttpStatus>> resultados = new ArrayList<>();
            for (String correo : new String[]{"carrera.a@example.test", "carrera.b@example.test"}) {
                Callable<HttpStatus> alta = () -> {
                    salida.await();
                    try {
                        servicio.crearOEnlazar(97199, correo, "clave-carrera");
                        return HttpStatus.CREATED;
                    } catch (ResponseStatusException e) {
                        return HttpStatus.valueOf(e.getStatusCode().value());
                    }
                };
                resultados.add(hilos.submit(alta));
            }
            salida.countDown();
            List<HttpStatus> estados = new ArrayList<>();
            for (Future<HttpStatus> resultado : resultados) {
                estados.add(resultado.get());
            }

            assertThat(estados).containsExactlyInAnyOrder(HttpStatus.CREATED, HttpStatus.CONFLICT);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM perfiles WHERE barbero_id = 97199", Integer.class))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM usuarios WHERE correo IN ('carrera.a@example.test', 'carrera.b@example.test')
                    """, Integer.class)).isEqualTo(1);
        } finally {
            hilos.shutdownNow();
            jdbc.update("""
                    DELETE u FROM usuarios u JOIN perfiles p ON p.id = u.id WHERE p.barbero_id = 97199
                    """);
            jdbc.update("DELETE FROM usuarios WHERE correo IN ('carrera.a@example.test', 'carrera.b@example.test')");
            jdbc.update("DELETE FROM barberos WHERE id = 97199");
        }
    }
}
