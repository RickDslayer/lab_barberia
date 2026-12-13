package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.barbero.DiaHorarioRequest;
import com.barberiaroyal.barberia.dto.barbero.DiaHorarioRequest.Bloque;
import com.barberiaroyal.barberia.repository.HorarioRepository;
import com.barberiaroyal.barberia.service.HorarioService;
import com.barberiaroyal.barberia.service.ReservaService;
import com.barberiaroyal.barberia.service.DisponibilidadService;
import com.barberiaroyal.barberia.service.BarberoAdminService;
import com.barberiaroyal.barberia.dto.barbero.BarberoRequest;
import com.barberiaroyal.barberia.dto.cita.ReservaRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:${MYSQL_TEST_PORT:3306}/barberia_test",
        "spring.datasource.username=${MYSQL_TEST_USER:barberia_test}",
        "spring.datasource.password=${MYSQL_TEST_PASSWORD}"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class HorarioMysqlTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired HorarioService servicio;
    @Autowired MockMvc mvc;
    @Autowired ReservaService reservas;
    @Autowired DisponibilidadService disponibilidad;
    @Autowired BarberoAdminService admin;
    @Autowired PlatformTransactionManager transacciones;
    @Autowired Clock reloj;
    @MockitoSpyBean HorarioRepository horarios;
    private Long id;

    @BeforeEach void preparar() {
        assertEquals("barberia_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        String nombre = "QA15 " + UUID.randomUUID();
        jdbc.update("INSERT INTO barberos(nombre, activo) VALUES (?, true)", nombre);
        id = jdbc.queryForObject("SELECT id FROM barberos WHERE nombre = ?", Long.class, nombre);
        jdbc.update("""
            INSERT INTO horarios_barberos(barbero_id,dia_semana,hora_inicio,hora_fin,activo)
            VALUES (?,0,'09:00','12:00',true),(?,1,'09:00','12:00',true),
                   (?,1,'14:00','18:00',true),(?,2,'09:00','19:00',false)
            """, id,id,id,id);
    }
    @AfterEach void limpiar() {
        if (id != null) {
            jdbc.update("DELETE FROM horarios_barberos WHERE barbero_id=?",id);
            jdbc.update("DELETE FROM barberos WHERE id=?",id);
        }
    }
    private List<Map<String,Object>> estado() {
        return jdbc.queryForList("""
            SELECT id,dia_semana,CAST(hora_inicio AS CHAR) inicio,CAST(hora_fin AS CHAR) fin,activo
            FROM horarios_barberos WHERE barbero_id=? ORDER BY dia_semana,hora_inicio
            """,id);
    }
    private DiaHorarioRequest dia(int dia, boolean activo, String inicio, String fin) {
        return new DiaHorarioRequest(dia,activo,List.of(new Bloque(inicio,fin)));
    }
    @Test void conservaIdsDomingoYDescansoYLeeMedianoche() {
        var antes = estado();
        var lunes = new DiaHorarioRequest(1,true,List.of(new Bloque("09:00","12:00"),new Bloque("14:00","18:00")));
        servicio.actualizar(id,List.of(lunes));
        assertEquals(antes,estado());
        servicio.actualizar(id,List.of(new DiaHorarioRequest(1,true,
                List.of(new Bloque("09:00","12:00"),new Bloque("14:00","24:00")))));
        var despues=estado();
        assertEquals(antes.get(0),despues.get(0));
        assertEquals(antes.get(1),despues.get(1));
        assertEquals(antes.get(2).get("id"),despues.get(2).get("id"));
        assertEquals("24:00:00",despues.get(2).get("fin"));
        assertEquals(antes.get(3),despues.get(3));
    }
    @Test void filaInvalidaYFalloDePersistenciaReviertenSemana() {
        var antes=estado();
        assertThrows(ResponseStatusException.class, () ->
                servicio.actualizar(id,List.of(dia(2,true,"09:00","20:00"),dia(3,true,"12:00","11:00"))));
        assertEquals(antes,estado());
        // El martes se actualiza antes de intentar insertar miércoles. Fallo dentro de la transacción.
        doThrow(new DataIntegrityViolationException("Fallo sintético QA15"))
                .when(horarios).insertar(id,3,"09:00:00","19:00:00",true);
        assertThrows(DataIntegrityViolationException.class, () ->
                servicio.actualizar(id,List.of(dia(2,true,"09:00","20:00"),dia(3,true,"09:00","19:00"))));
        assertEquals(antes,estado());
    }
    @Test void dosCambiosConcurrentesNoPierdenDiasOmitidos() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            var salida = new CountDownLatch(1);
            var uno = executor.submit(() -> { salida.await(); return servicio.actualizar(id,List.of(dia(2,true,"09:00","20:00"))); });
            var dos = executor.submit(() -> { salida.await(); return servicio.actualizar(id,List.of(dia(3,true,"10:00","19:00"))); });
            salida.countDown();
            uno.get(20, TimeUnit.SECONDS);
            dos.get(20, TimeUnit.SECONDS);
        }
        assertEquals(5,estado().size());
        assertTrue(estado().stream().anyMatch(f -> "20:00:00".equals(f.get("fin"))));
        assertTrue(estado().stream().anyMatch(f -> "10:00:00".equals(f.get("inicio"))));
    }
    @Test void permisosYRecargaHttp() throws Exception {
        String ruta="/api/admin/barberos/"+id+"/horario";
        String json="""
            [{"dia":2,"activo":false,"bloques":[{"inicio":"09:00","fin":"24:00"}]}]
            """;
        mvc.perform(put(ruta).with(csrf()).contentType("application/json").content(json))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(ruta).with(user("qa").roles("BARBERO")).with(csrf()).contentType("application/json").content(json))
                .andExpect(status().isForbidden());
        mvc.perform(put(ruta).with(user("qa").roles("ADMIN")).contentType("application/json").content(json))
                .andExpect(status().isForbidden());
        mvc.perform(put(ruta).with(user("qa").roles("ADMIN")).with(csrf()).contentType("application/json").content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/admin/barberos/-1/horario").with(user("qa").roles("ADMIN")).with(csrf()).contentType("application/json").content(json))
                .andExpect(status().isNotFound());
        mvc.perform(put(ruta).with(user("qa").roles("ADMIN")).with(csrf()).contentType("application/json").content(json))
                .andExpect(status().isOk()).andExpect(jsonPath("$[3].horaFin").value("24:00:00"))
                .andExpect(jsonPath("$[3].activo").value(false));
        mvc.perform(get("/api/admin/barberos").with(user("qa").roles("ADMIN")))
                .andExpect(status().isOk());
        assertEquals("24:00:00",estado().get(3).get("fin"));
    }
    private LocalDate proximoLunes() {
        return LocalDate.now(reloj).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }
    private long crearServicio(String nombre, int duracion) {
        jdbc.update("INSERT INTO servicios(nombre,precio,duracion_minutos) VALUES (?,1000,?)", nombre,duracion);
        return jdbc.queryForObject("SELECT id FROM servicios WHERE nombre=?",Long.class,nombre);
    }
    private boolean disponible(LocalDate fecha,List<Long> servicios,String hora) {
        return disponibilidad.dia(fecha,servicios).stream().anyMatch(f ->
                hora.equals(f.inicio()) && f.barberos().stream().anyMatch(b -> b.id()==id));
    }
    @Test void disponibilidadRespetaDescansoInactivosYDuracionTotal() {
        String nombre1="QA15 A "+UUID.randomUUID(), nombre2="QA15 B "+UUID.randomUUID();
        try {
            long s1=crearServicio(nombre1,30), s2=crearServicio(nombre2,30);
            LocalDate fecha=proximoLunes();
            assertTrue(disponible(fecha,List.of(s1),"11:30"));
            assertFalse(disponible(fecha,List.of(s1,s2),"11:30"));
            assertFalse(disponible(fecha,List.of(s1),"12:00"));
            assertTrue(disponible(fecha,List.of(s1,s2),"14:00"));
            assertFalse(disponible(fecha.plusDays(1),List.of(s1),"09:00"));
            admin.editar(id,new BarberoRequest("QA15 desactivado",null,false));
            assertFalse(disponible(fecha,List.of(s1),"09:00"));
        } finally {
            jdbc.update("DELETE FROM servicios WHERE nombre IN (?,?)",nombre1,nombre2);
        }
    }
    @Test void reservaEsperaCambioDeJornadaYRevalida() throws Exception {
        verificarReservaConcurrente(false);
    }
    @Test void reservaEsperaDesactivacionYRevalida() throws Exception {
        verificarReservaConcurrente(true);
    }
    private void verificarReservaConcurrente(boolean desactivar) throws Exception {
        String nombre="QA15 reserva "+UUID.randomUUID();
        String correo=UUID.randomUUID()+"@example.test";
        long servicioId=crearServicio(nombre,30);
        var cambioEscrito=new CountDownLatch(1);
        var liberar=new CountDownLatch(1);
        try (var executor=Executors.newFixedThreadPool(2)) {
            var cambio=executor.submit(() -> {
                new TransactionTemplate(transacciones).executeWithoutResult(tx -> {
                    if(desactivar) admin.editar(id,new BarberoRequest("QA15 inactivo",null,false));
                    else servicio.actualizar(id,List.of(dia(1,true,"14:00","18:00")));
                    cambioEscrito.countDown();
                    try {
                        if(!liberar.await(15,TimeUnit.SECONDS)) throw new IllegalStateException("Tiempo QA");
                    } catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
                });
            });
            try {
                assertTrue(cambioEscrito.await(10,TimeUnit.SECONDS));
                var iniciada=new CountDownLatch(1);
                var reserva=executor.submit(() -> {
                    iniciada.countDown();
                    return reservas.crear(new ReservaRequest("Persona Prueba",correo,List.of(servicioId),id,proximoLunes(),"09:00"));
                });
                assertTrue(iniciada.await(5,TimeUnit.SECONDS));
                assertThrows(TimeoutException.class,()->reserva.get(250,TimeUnit.MILLISECONDS));
                liberar.countDown();
                cambio.get(20,TimeUnit.SECONDS);
                var fallo=assertThrows(ExecutionException.class,()->reserva.get(20,TimeUnit.SECONDS));
                assertInstanceOf(ResponseStatusException.class,fallo.getCause());
                assertEquals(400,((ResponseStatusException)fallo.getCause()).getStatusCode().value());
                assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE barbero_id=?",Long.class,id));
            } finally { liberar.countDown(); }
        } finally {
            // Limpieza exclusiva de los datos de esta prueba (también ante regresiones).
            jdbc.update("DELETE FROM citas WHERE barbero_id=?",id);
            jdbc.update("DELETE FROM clientes WHERE correo=?",correo);
            jdbc.update("DELETE FROM servicios WHERE id=?",servicioId);
        }
    }
}
