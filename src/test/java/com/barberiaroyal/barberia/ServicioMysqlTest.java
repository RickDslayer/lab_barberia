package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.servicio.ServicioDTO;
import com.barberiaroyal.barberia.dto.servicio.ServicioActivoRequest;
import com.barberiaroyal.barberia.exception.ServicioConflictException;
import com.barberiaroyal.barberia.repository.ServicioRepository;
import com.barberiaroyal.barberia.service.ServicioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import java.sql.SQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Base separada: ninguna prueba utiliza la URL ni el usuario de desarrollo.
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_TEST_PORT:3306}/barberia_test",
    "spring.datasource.username=${MYSQL_TEST_USER:barberia_test}",
    "spring.datasource.password=${MYSQL_TEST_PASSWORD}",
    "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ServicioMysqlTest {
    @Autowired ServicioService service;
    @Autowired ServicioRepository repository;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired PlatformTransactionManager transactionManager;

    private static ServicioDTO dto(String nombre, String precio, int duracion) {
        return new ServicioDTO(nombre, new BigDecimal(precio), duracion, null, "scissors", true);
    }
    private static String nombrePrueba() { return "QA13 " + UUID.randomUUID(); }
    private void comprobarBase() {
        assertEquals("barberia_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    @Test void persisteEnTransaccionesIndependientesYEliminaSinReferencias() {
        comprobarBase();
        String nombre = nombrePrueba();
        try {
            var creado = service.crear(dto(nombre, "12345.67", 30));
            assertNotNull(creado.id());
            assertEquals(0, new BigDecimal("12345.67").compareTo(repository.findById(creado.id()).orElseThrow().getPrecio()));
            service.editar(creado.id(), dto(nombre, "34567.89", 55));
            var editado = repository.findById(creado.id()).orElseThrow();
            assertEquals(55, editado.getDuracionMinutos());
            assertEquals(0, new BigDecimal("34567.89").compareTo(editado.getPrecio()));
            service.cambiarActivo(creado.id(), new ServicioActivoRequest(false));
            assertFalse(repository.listarActivos().stream().anyMatch(s -> s.id().equals(creado.id())));
            service.cambiarActivo(creado.id(), new ServicioActivoRequest(true));
            assertTrue(repository.listarActivos().stream().anyMatch(s -> s.id().equals(creado.id())));
            service.eliminar(creado.id());
            assertFalse(repository.existsById(creado.id()));
        } finally {
            jdbc.update("DELETE FROM servicios WHERE nombre = ?", nombre);
        }
    }

    @Test @Transactional void indiceNormalizadoConservaNombreImportadoYRechazaVariantes() {
        comprobarBase();
        String nombre = nombrePrueba();
        String original = "  " + nombre + "\u00a0\u2003clásico ";
        jdbc.update("INSERT INTO servicios (nombre,precio,duracion_minutos) VALUES (?, ?, 30)", original, new BigDecimal("123.123456789012"));
        assertEquals(original, jdbc.queryForObject("SELECT nombre FROM servicios WHERE nombre_normalizado = ?", String.class, nombre + " clasico"));
        assertEquals(0, new BigDecimal("123.123456789012").compareTo(jdbc.queryForObject("SELECT precio FROM servicios WHERE nombre_normalizado = ?", BigDecimal.class, nombre + " clasico")));
        assertTrue(repository.existsByNombreNormalizado(nombre.toUpperCase(java.util.Locale.ROOT) + " CLASICO"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO servicios (nombre,precio,duracion_minutos) VALUES (?,1,30)", nombre + " clasico"));
    }

    @Test @Transactional void mysqlRechazaNombreNormalizadoDemasiadoCorto() {
        comprobarBase();
        var fallo = assertThrows(DataAccessException.class, () -> jdbc.update(
                "INSERT INTO servicios (nombre,precio,duracion_minutos) VALUES (?,1,30)", "\u00a0\u2003A\u00a0"));
        var sql = assertInstanceOf(SQLException.class, fallo.getMostSpecificCause());
        assertEquals(3819, sql.getErrorCode());
    }

    @Test @Transactional @Sql("/datos/transicion.sql")
    void modificaCatalogoSinCambiarInstantaneasYDesactiva() throws Exception {
        comprobarBase();
        var detalles = jdbc.queryForList("SELECT * FROM cita_servicios WHERE cita_id BETWEEN 96001 AND 96004 ORDER BY cita_id, orden");
        var cabeceras = jdbc.queryForList("SELECT id, servicio_id, hora_inicio, hora_fin FROM citas WHERE id BETWEEN 96001 AND 96004 ORDER BY id");
        service.editar(96001L, dto("Corte transición nuevo", "78000.00", 70));
        service.cambiarActivo(96001L, new ServicioActivoRequest(false));
        assertEquals(detalles, jdbc.queryForList("SELECT * FROM cita_servicios WHERE cita_id BETWEEN 96001 AND 96004 ORDER BY cita_id, orden"));
        assertEquals(cabeceras, jdbc.queryForList("SELECT id, servicio_id, hora_inicio, hora_fin FROM citas WHERE id BETWEEN 96001 AND 96004 ORDER BY id"));
        assertFalse(repository.listarActivos().stream().anyMatch(s -> s.id().equals(96001L)));
        mvc.perform(get("/api/admin/citas").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test @Transactional @Sql("/datos/transicion.sql")
    void protegeReferenciaPrincipalPorHttpYClaveForanea() throws Exception {
        comprobarBase();
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("DELETE FROM servicios WHERE id = 96001"));
        mvc.perform(delete("/api/admin/servicios/96001").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errores.id").exists());
    }

    @Test @Transactional @Sql("/datos/transicion.sql")
    void protegeServicioExclusivamenteSecundarioPorHttpYClaveForanea() throws Exception {
        comprobarBase();
        jdbc.update("INSERT INTO servicios (id,nombre,precio,duracion_minutos) VALUES (96003,'Servicio QA secundario',1000,5)");
        jdbc.update("INSERT INTO cita_servicios (cita_id,servicio_id,orden,precio,duracion_minutos) VALUES (96001,96003,3,1000,5)");
        assertEquals(0L, jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE servicio_id=96003", Long.class));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("DELETE FROM servicios WHERE id=96003"));
        mvc.perform(delete("/api/admin/servicios/96003").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errores.id").exists());
    }

    @Test void altasConcurrentesDeNombreEquivalente() throws Exception {
        comprobarBase();
        String nombre = nombrePrueba();
        var listo = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> primera = () -> altaConcurrente(listo, inicio, nombre + " clásico");
            Callable<Boolean> segunda = () -> altaConcurrente(listo, inicio, " " + nombre + "\u00a0CLASICO ");
            var a = pool.submit(primera);
            var b = pool.submit(segunda);
            boolean ambosListos = listo.await(5, TimeUnit.SECONDS);
            inicio.countDown();
            assertTrue(ambosListos);
            assertNotEquals(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM servicios WHERE nombre_normalizado=?", Long.class, nombre + " clasico"));
        } finally {
            inicio.countDown();
            jdbc.update("DELETE FROM servicios WHERE nombre_normalizado=?", nombre + " clasico");
        }
    }
    private boolean altaConcurrente(CountDownLatch listo, CountDownLatch inicio, String nombre) throws InterruptedException {
        listo.countDown();
        if (!inicio.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("No se abrió la barrera");
        try { service.crear(dto(nombre, "1000", 30)); return true; }
        catch (ServicioConflictException e) { assertEquals("nombre", e.getCampo()); return false; }
    }

    @Test void referenciaConcurrenteImpideEliminacion() throws Exception {
        comprobarBase();
        String nombre = nombrePrueba();
        Long servicio = null, barbero = null, cliente = null;
        try {
            servicio = service.crear(dto(nombre, "1000", 30)).id();
            jdbc.update("INSERT INTO barberos(nombre) VALUES (?)", nombre);
            barbero = jdbc.queryForObject("SELECT id FROM barberos WHERE nombre=?", Long.class, nombre);
            String correo = UUID.randomUUID() + "@example.test";
            jdbc.update("INSERT INTO clientes(nombre,correo) VALUES (?,?)", nombre, correo);
            cliente = jdbc.queryForObject("SELECT id FROM clientes WHERE correo=?", Long.class, correo);
            long s = servicio, b = barbero, c = cliente;
            try (var pool = Executors.newSingleThreadExecutor()) {
                var comenzando = new CountDownLatch(1);
                var futuro = new java.util.concurrent.atomic.AtomicReference<Future<?>>();
                new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
                    jdbc.update("INSERT INTO citas(fecha,hora_inicio,hora_fin,estado,servicio_id,cliente_id,barbero_id) VALUES ('2031-01-06','09:00','09:30','cancelada',?,?,?)", s,c,b);
                    futuro.set(pool.submit(() -> { comenzando.countDown(); service.eliminar(s); }));
                    try {
                        assertTrue(comenzando.await(5, TimeUnit.SECONDS));
                        // La FK mantiene el bloqueo hasta que se confirma la cita.
                        assertThrows(TimeoutException.class, () -> futuro.get().get(250, TimeUnit.MILLISECONDS));
                    } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
                });
                var error = assertThrows(ExecutionException.class, () -> futuro.get().get(15, TimeUnit.SECONDS));
                assertInstanceOf(ServicioConflictException.class, error.getCause());
                assertTrue(repository.existsById(s));
                assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE servicio_id=? AND cliente_id=?", Long.class, s,c));
            }
        } finally {
            if (servicio != null && cliente != null) jdbc.update("DELETE FROM citas WHERE servicio_id=? AND cliente_id=?", servicio, cliente);
            if (cliente != null) jdbc.update("DELETE FROM clientes WHERE id=?", cliente);
            if (barbero != null) jdbc.update("DELETE FROM barberos WHERE id=?", barbero);
            if (servicio != null) jdbc.update("DELETE FROM servicios WHERE id=?", servicio);
        }
    }
}
