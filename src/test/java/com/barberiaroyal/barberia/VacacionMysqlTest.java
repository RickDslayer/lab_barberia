package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.vacacion.VacacionRequest;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository;
import com.barberiaroyal.barberia.service.VacacionPropiaService;
import java.security.Principal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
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
class VacacionMysqlTest {
    static final String RUTA = "/api/barbero/vacaciones";
    @Autowired JdbcTemplate jdbc;
    @Autowired VacacionPropiaService servicio;
    @Autowired BarberoRepository barberos;
    @Autowired DisponibilidadRepository disponibilidad;
    @Autowired PlatformTransactionManager tx;
    @Autowired Clock reloj;
    @Autowired MockMvc mvc;
    final List<Long> ids = new ArrayList<>(), usuarios = new ArrayList<>();
    String correoA, correoB;
    LocalDate dia;

    @BeforeEach void preparar() {
        assertEquals("barberia_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        correoA = cuenta(); correoB = cuenta();
        dia = LocalDate.now(reloj).plusDays(2);
    }
    String cuenta() {
        String nombre = "QA16 " + UUID.randomUUID(), correo = UUID.randomUUID()+"@example.test";
        jdbc.update("INSERT INTO barberos(nombre) VALUES (?)", nombre);
        long id = jdbc.queryForObject("SELECT id FROM barberos WHERE nombre=?", Long.class,nombre);
        ids.add(id);
        jdbc.update("INSERT INTO usuarios(correo,contrasena) VALUES (?,?)",correo,"qa-sintetica");
        long u = jdbc.queryForObject("SELECT id FROM usuarios WHERE correo=?",Long.class,correo);
        usuarios.add(u);
        jdbc.update("INSERT INTO perfiles(id,nombre,rol,barbero_id) VALUES (?,?,'barbero',?)",u,nombre,id);
        return correo;
    }
    @AfterEach void limpiar() {
        for(long u:usuarios) jdbc.update("DELETE FROM usuarios WHERE id=?",u);
        for(long id:ids) {
            jdbc.update("DELETE FROM vacaciones_barberos WHERE barbero_id=?",id);
            jdbc.update("DELETE FROM barberos WHERE id=?",id);
        }
    }
    Principal a() { return () -> correoA; }
    Principal b() { return () -> correoB; }
    VacacionRequest rango(int inicio,int fin) { return new VacacionRequest(dia.plusDays(inicio),dia.plusDays(fin),null); }
    void estado(long id,String estado) {
        new TransactionTemplate(tx).executeWithoutResult(s -> {
            barberos.bloquear(ids.getFirst()).orElseThrow();
            assertEquals(1,jdbc.update("UPDATE vacaciones_barberos SET estado=? WHERE id=? AND barbero_id=? AND estado='pendiente'",estado,id,ids.getFirst()));
        });
    }
    void conflicto(Runnable accion) {
        assertEquals(409,assertThrows(ResponseStatusException.class,accion::run).getStatusCode().value());
    }
    @Test void persistePropiedadEstadoFechaUtcYNull() {
        var antes = Instant.now().minusSeconds(2);
        var v = servicio.solicitar(a(),new VacacionRequest(dia,dia,"   "));
        assertTrue(v.id()>0); assertNull(v.motivo()); assertEquals("pendiente",v.estado());
        assertFalse(v.creadoEn().isBefore(antes)); assertFalse(v.creadoEn().isAfter(Instant.now().plusSeconds(2)));
        assertEquals(List.of(v),servicio.listar(a()));
        assertTrue(servicio.listar(b()).isEmpty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->servicio.retirar(b(),v.id())).getStatusCode().value());
        servicio.retirar(a(),v.id());
        assertTrue(servicio.listar(a()).isEmpty());
    }
    @Test void solapamientosInclusivosYEstados() {
        var v=servicio.solicitar(a(),rango(2,6));
        for(int[] fechas:List.of(new int[]{2,6},new int[]{3,4},new int[]{0,2},new int[]{6,8},new int[]{0,8}))
            conflicto(()->servicio.solicitar(a(),rango(fechas[0],fechas[1])));
        assertTrue(disponibilidad.vacacionesAprobadas(dia,dia.plusDays(10)).stream().noneMatch(x->x.barberoId()==ids.getFirst()));
        servicio.solicitar(a(),rango(7,8)); servicio.solicitar(b(),rango(2,6));
        estado(v.id(),"aprobado");
        conflicto(()->servicio.solicitar(a(),rango(2,6)));
        conflicto(()->servicio.retirar(a(),v.id()));
        assertTrue(disponibilidad.vacacionesAprobadas(dia,dia.plusDays(10)).stream().anyMatch(x->x.barberoId()==ids.getFirst()));
        var rechazada=servicio.solicitar(a(),rango(10,12));
        estado(rechazada.id(),"rechazado");
        conflicto(()->servicio.retirar(a(),rechazada.id()));
        servicio.solicitar(a(),rango(10,12));
        assertEquals(4,servicio.listar(a()).size());
    }
    @Test void permisosCsrfYDatosManipulados() throws Exception {
        String json = """
            {"fechaInicio":"%s","fechaFin":"%s","motivo":"QA","barberoId":%d,"estado":"aprobado","creadoEn":"2000-01-01T00:00:00Z"}
            """.formatted(dia,dia,ids.getLast());
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get(RUTA).with(user("sin-vinculo").roles("BARBERO"))).andExpect(status().isForbidden());
        mvc.perform(post(RUTA).with(user(correoA).roles("BARBERO")).contentType("application/json").content(json)).andExpect(status().isForbidden());
        mvc.perform(post(RUTA).with(user(correoA).roles("BARBERO")).with(csrf()).contentType("application/json").content(json))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.estado").value("pendiente")).andExpect(jsonPath("$.creadoEn").exists());
        var v=servicio.listar(a()).getFirst();
        assertTrue(servicio.listar(b()).isEmpty());
        mvc.perform(get(RUTA).with(user(correoB).roles("BARBERO"))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(RUTA+"/"+v.id()).with(user(correoB).roles("BARBERO")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete(RUTA+"/"+v.id()).with(user(correoA).roles("BARBERO"))).andExpect(status().isForbidden());
        mvc.perform(post(RUTA).with(user(correoA).roles("BARBERO")).with(csrf()).contentType("application/json").content("{\"fechaInicio\":\"invalid\"}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.codigo").value("BAD_REQUEST"));
        mvc.perform(post(RUTA).with(user(correoA).roles("BARBERO")).with(csrf()).contentType("application/json").content("{}"))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.fechaInicio").exists());
        mvc.perform(delete(RUTA+"/"+v.id()).with(user(correoA).roles("BARBERO")).with(csrf())).andExpect(status().isNoContent());
    }
    @Test void dosSesionesRealesYConflictoDePestanaAntigua() throws Exception {
        var loginA = mvc.perform(post("/api/sesion").with(csrf()).contentType("application/json")
                .content("""
                    {"correo":"%s","contrasena":"qa-sintetica","panel":"barbero"}
                    """.formatted(correoA))).andExpect(status().isOk()).andReturn();
        var loginB = mvc.perform(post("/api/sesion").with(csrf()).contentType("application/json")
                .content("""
                    {"correo":"%s","contrasena":"qa-sintetica","panel":"barbero"}
                    """.formatted(correoB))).andExpect(status().isOk()).andReturn();
        var sesionA = (org.springframework.mock.web.MockHttpSession) loginA.getRequest().getSession(false);
        var sesionB = (org.springframework.mock.web.MockHttpSession) loginB.getRequest().getSession(false);
        assertNotNull(sesionA); assertNotNull(sesionB);
        assertNotEquals(sesionA.getId(), sesionB.getId());
        mvc.perform(post(RUTA).session(sesionA).with(csrf()).contentType("application/json")
                .content("""
                    {"fechaInicio":"%s","fechaFin":"%s","motivo":"solo A"}
                    """.formatted(dia,dia))).andExpect(status().isCreated());
        var v=servicio.listar(a()).getFirst();
        mvc.perform(get(RUTA).session(sesionA)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("solo A"));
        mvc.perform(get(RUTA).session(sesionB)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete(RUTA+"/"+v.id()).session(sesionB).with(csrf())).andExpect(status().isNotFound());
        estado(v.id(),"aprobado");
        mvc.perform(delete(RUTA+"/"+v.id()).session(sesionA).with(csrf()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.codigo").value("CONFLICT"));
        assertEquals("aprobado",servicio.listar(a()).getFirst().estado());
        mvc.perform(delete("/api/sesion").session(sesionA).with(csrf())).andExpect(status().isNoContent());
        assertTrue(sesionA.isInvalid());
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(get(RUTA).session(sesionB)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
    int resultado(Runnable op) {
        try { op.run(); return 200; }
        catch(ResponseStatusException e) { return e.getStatusCode().value(); }
    }
    List<Integer> carrera(Runnable uno,Runnable dos) throws Exception {
        try(var pool=Executors.newFixedThreadPool(2)) {
            var listos=new CountDownLatch(2); var salida=new CountDownLatch(1);
            var f1=pool.submit(()->{listos.countDown();salida.await();return resultado(uno);});
            var f2=pool.submit(()->{listos.countDown();salida.await();return resultado(dos);});
            assertTrue(listos.await(5,TimeUnit.SECONDS)); salida.countDown();
            var valores=new ArrayList<>(List.of(f1.get(20,TimeUnit.SECONDS),f2.get(20,TimeUnit.SECONDS)));
            Collections.sort(valores); return valores;
        }
    }
    @Test void concurrenciaCruceYNoCruce() throws Exception {
        assertEquals(List.of(200,409),carrera(()->servicio.solicitar(a(),rango(0,2)),()->servicio.solicitar(a(),rango(2,4))));
        assertEquals(List.of(200,200),carrera(()->servicio.solicitar(a(),rango(8,9)),()->servicio.solicitar(a(),rango(10,11))));
        assertEquals(3,servicio.listar(a()).size());
    }
    @Test void dobleRetirada() throws Exception {
        var v=servicio.solicitar(a(),rango(0,0));
        assertEquals(List.of(200,404),carrera(()->servicio.retirar(a(),v.id()),()->servicio.retirar(a(),v.id())));
    }
    @Test void carreraRetiradaYAprobacionCondicionada() throws Exception {
        var v=servicio.solicitar(a(),rango(0,0));
        var resultado=carrera(()->servicio.retirar(a(),v.id()),()->new TransactionTemplate(tx).executeWithoutResult(s->{
            barberos.bloquear(ids.getFirst()).orElseThrow();
            if(jdbc.update("UPDATE vacaciones_barberos SET estado='aprobado' WHERE id=? AND barbero_id=? AND estado='pendiente'",v.id(),ids.getFirst())!=1)
                throw new ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        }));
        assertEquals(200,resultado.getFirst());
        if(resultado.getLast()==409) assertEquals("aprobado",servicio.listar(a()).getFirst().estado());
        else {assertEquals(404,resultado.getLast());assertTrue(servicio.listar(a()).isEmpty());}
    }
}
