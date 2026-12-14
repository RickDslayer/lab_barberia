package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.vacacion.*;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import com.barberiaroyal.barberia.service.VacacionAdminService;
import com.barberiaroyal.barberia.service.ReservaService;
import com.barberiaroyal.barberia.dto.cita.ReservaRequest;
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
    @Autowired VacacionAdminService admin;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    com.barberiaroyal.barberia.service.ImpactoVacacionesService impacto;
    @Autowired ReservaService reservas;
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

    static final String ADMIN = "/api/admin/vacaciones";

    VacacionAdminRequest datos(long barbero, int inicio, int fin, String motivo, String estado, VacacionAdminResponse original) {
        return new VacacionAdminRequest(barbero, dia.plusDays(inicio), dia.plusDays(fin), motivo, estado, original);
    }

    @Test void administracionCrudContadorYDisponibilidad() {
        long b = ids.getFirst(), otro = ids.getLast(), base = admin.pendientes();
        var v = admin.guardar(null,datos(b,0,0,"  ", "pendiente",null));
        assertNull(v.motivo());
        assertEquals(base+1,admin.pendientes());
        assertEquals(jdbc.queryForObject("SELECT nombre FROM barberos WHERE id=?",String.class,b),v.nombreBarbero());
        assertTrue(admin.listar().contains(v));
        var aprobada = admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","aprobado",v));
        assertEquals(base,admin.pendientes());
        assertEquals("aprobado",servicio.listar(a()).getFirst().estado());
        assertTrue(disponibilidad.vacacionesAprobadas(dia,dia).stream().anyMatch(x->x.barberoId()==b));
        conflicto(()->admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","rechazado",v)));
        var movida = admin.guardar(v.id(),datos(otro,1,2,"  Motivo  nuevo ", "aprobado",aprobada));
        assertEquals(v.creadoEn(),movida.creadoEn());
        assertEquals("Motivo nuevo",movida.motivo());
        assertTrue(servicio.listar(a()).isEmpty());
        assertEquals(v.id(),servicio.listar(b()).getFirst().id());
        assertTrue(disponibilidad.vacacionesAprobadas(dia,dia).stream().noneMatch(x->x.barberoId()==b));
        assertTrue(disponibilidad.vacacionesAprobadas(dia.plusDays(2),dia.plusDays(2)).stream().anyMatch(x->x.barberoId()==otro));
        var rechazada = admin.resolver(v.id(),new VacacionEstadoRequest("aprobado","rechazado",movida));
        assertEquals("rechazado",rechazada.estado());
        assertTrue(disponibilidad.vacacionesAprobadas(dia,dia.plusDays(2)).stream().noneMatch(x->x.barberoId()==otro));
        admin.eliminar(v.id(),"rechazado",null);
        assertTrue(servicio.listar(b()).isEmpty());
        assertEquals(base,admin.pendientes());
    }

    @Test void altasValidacionesCrucesYCorreccionHistorica() {
        long b=ids.getFirst();
        var v=admin.guardar(null,datos(b,0,2,"x".repeat(120),"aprobado",null));
        assertEquals(120,v.motivo().length());
        conflicto(()->admin.guardar(null,datos(b,2,3,null,"pendiente",null)));
        var rechazada=admin.guardar(null,datos(b,2,3,null,"rechazado",null));
        conflicto(()->admin.resolver(rechazada.id(),new VacacionEstadoRequest("rechazado","aprobado",rechazada)));
        assertEquals(v,admin.guardar(v.id(),datos(b,0,2,v.motivo(),"aprobado",v)));
        assertEquals(v,admin.resolver(v.id(),new VacacionEstadoRequest("aprobado","aprobado",v)));
        assertThrows(VacacionInvalidaException.class,()->admin.guardar(null,datos(b,3,2,null,"pendiente",null)));
        assertThrows(VacacionInvalidaException.class,()->admin.guardar(null,datos(b,3,3,"x".repeat(121),"pendiente",null)));
        assertThrows(VacacionInvalidaException.class,()->admin.guardar(null,datos(b,3,3,null,"otro",null)));
        assertThrows(VacacionInvalidaException.class,()->admin.guardar(null,datos(Long.MAX_VALUE,3,3,null,"pendiente",null)));
        assertThrows(VacacionInvalidaException.class,()->admin.guardar(null,new VacacionAdminRequest(b,null,dia,null,"pendiente",null)));
        var antigua=admin.guardar(null,datos(b,-1000,-900,null,"aprobado",null));
        assertEquals(dia.minusDays(1000),antigua.fechaInicio());
    }

    @Test void dosAdministradoresYRetiradaReal() throws Exception {
        var v=servicio.solicitar(a(),rango(0,0));
        assertEquals(List.of(200,409),carrera(
            ()->admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","aprobado",null)),
            ()->admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","rechazado",null))));
        var otra=servicio.solicitar(a(),rango(4,4));
        var resultado=carrera(()->servicio.retirar(a(),otra.id()),
            ()->admin.resolver(otra.id(),new VacacionEstadoRequest("pendiente","aprobado",null)));
        assertEquals(200,resultado.getFirst());
        assertTrue(List.of(404,409).contains(resultado.getLast()));
    }

    @Test void cambiosConcurrentesDePropietarioYResolucion() throws Exception {
        long b=ids.getFirst(), otro=ids.getLast();
        var v=admin.guardar(null,datos(b,0,0,null,"pendiente",null));
        assertEquals(List.of(200,409),carrera(
            ()->admin.guardar(v.id(),datos(otro,1,1,"cambio","pendiente",v)),
            ()->admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","aprobado",v))));
        var actual=admin.listar().stream().filter(x->x.id()==v.id()).findFirst().orElseThrow();
        if(actual.estado().equals("aprobado")) assertEquals(b,actual.barberoId());
        else assertEquals(otro,actual.barberoId());
        assertEquals(List.of(200,409),carrera(
            ()->admin.guardar(v.id(),datos(b,4,4,"uno","rechazado",actual)),
            ()->admin.guardar(v.id(),datos(otro,5,5,"dos","rechazado",actual))));
    }

    @Test void apiAdministrativaPermisosCsrfYEstadoObsoleto() throws Exception {
        long b=ids.getFirst();
        String json="{\"barberoId\":"+b+",\"fechaInicio\":\""+dia+"\",\"fechaFin\":\""+dia+"\",\"estado\":\"pendiente\"}";
        mvc.perform(get(ADMIN)).andExpect(status().isUnauthorized());
        mvc.perform(get(ADMIN).with(user(correoA).roles("BARBERO"))).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).with(user(correoA).roles("BARBERO")).with(csrf()).contentType("application/json").content(json)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).with(user("admin").roles("ADMIN")).with(csrf().useInvalidToken()).contentType("application/json").content(json)).andExpect(status().isForbidden());
        mvc.perform(post(ADMIN).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errores.barberoId").exists());
        mvc.perform(post(ADMIN).with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(json)).andExpect(status().isCreated()).andExpect(jsonPath("$.nombreBarbero").exists());
        long id=servicio.listar(a()).getFirst().id();
        mvc.perform(get(ADMIN+"/pendientes/conteo").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.pendientes").isNumber());
        String decidir="{\"estadoEsperado\":\"pendiente\",\"estado\":\"aprobado\"}";
        mvc.perform(patch(ADMIN+"/"+id+"/estado").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(decidir)).andExpect(status().isOk());
        mvc.perform(patch(ADMIN+"/"+id+"/estado").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(decidir)).andExpect(status().isConflict());
        mvc.perform(get(RUTA).with(user(correoA).roles("BARBERO"))).andExpect(status().isOk()).andExpect(jsonPath("$[0].estado").value("aprobado"));
        mvc.perform(delete(ADMIN+"/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete(ADMIN+"/"+id).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound());
    }

    @Test void eliminarProtegeEdicionDeMismoEstado() throws Exception {
        var v=admin.guardar(null,datos(ids.getFirst(),0,1,null,"pendiente",null));
        var corregida=admin.guardar(v.id(),datos(ids.getFirst(),1,2,"corregida","pendiente",v));
        assertNotEquals(v.version(),corregida.version());
        mvc.perform(delete(ADMIN+"/"+v.id()).param("estadoEsperado","pendiente")
                .header("If-Match","\""+v.version()+"\"").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isConflict());
        assertEquals(corregida.id(),servicio.listar(a()).getFirst().id());
        mvc.perform(delete(ADMIN+"/"+v.id()).param("estadoEsperado","pendiente")
                .header("If-Match","\""+corregida.version()+"\"").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        assertTrue(servicio.listar(a()).isEmpty());
    }

    @Test void rollbackDeAltaAdministrativa() {
        long b=ids.getFirst(), base=admin.pendientes();
        var plantilla=new TransactionTemplate(tx);
        plantilla.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
        assertThrows(IllegalStateException.class,()->plantilla.executeWithoutResult(s->{
            admin.guardar(null,datos(b,0,0,null,"aprobado",null));
            throw new IllegalStateException("Fallo sintético después de insertar");
        }));
        assertEquals(base,admin.pendientes());
        assertTrue(servicio.listar(a()).isEmpty());
    }

    @Test void aprobacionConcurrenteConReservaNoBorraCitas() throws Exception {
        long b=ids.getFirst();
        LocalDate fecha=dia;
        if(fecha.getDayOfWeek()==DayOfWeek.SUNDAY) fecha=fecha.plusDays(1);
        final LocalDate turno=fecha;
        String nombreServicio="QA17 "+UUID.randomUUID(), correo=UUID.randomUUID()+"@example.test";
        jdbc.update("INSERT INTO servicios(nombre,precio,duracion_minutos) VALUES (?,10,30)",nombreServicio);
        long sid=jdbc.queryForObject("SELECT id FROM servicios WHERE nombre=?",Long.class,nombreServicio);
        try {
            jdbc.update("INSERT INTO horarios_barberos(barbero_id,dia_semana,hora_inicio,hora_fin,activo) VALUES (?,?,'09:00','19:00',1)",b,turno.getDayOfWeek().getValue());
            var v=admin.guardar(null,new VacacionAdminRequest(b,turno,turno,null,"pendiente",null));
            var solicitud=new ReservaRequest("Cliente Prueba",correo,List.of(sid),b,turno,"10:00");
            var afectadas = new java.util.concurrent.atomic.AtomicReference<Long>();
            var resultado=carrera(()->afectadas.set(admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","aprobado",null)).citasAfectadas()),()->reservas.crear(solicitud));
            assertEquals(200,resultado.getFirst());
            long citas=jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE barbero_id=?",Long.class,b);
            assertEquals(resultado.getLast()==200?1L:0L,citas);
            assertEquals(citas,afectadas.get());
            assertEquals("aprobado",servicio.listar(a()).getFirst().estado());
            assertThrows(ResponseStatusException.class,()->reservas.crear(solicitud));
            assertEquals(citas,jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE barbero_id=?",Long.class,b));
        } finally {
            jdbc.update("DELETE FROM cita_servicios WHERE cita_id IN (SELECT id FROM citas WHERE barbero_id=?)",b);
            jdbc.update("DELETE FROM citas WHERE barbero_id=?",b);
            jdbc.update("DELETE FROM clientes WHERE correo=?",correo);
            jdbc.update("DELETE FROM horarios_barberos WHERE barbero_id=?",b);
            jdbc.update("DELETE FROM servicios WHERE id=?",sid);
        }
    }

    @Test void dosSesionesRealesAdminYBarberoConSnapshotHttp() throws Exception {
        String correoAdmin=UUID.randomUUID()+"@example.test";
        jdbc.update("INSERT INTO usuarios(correo,contrasena) VALUES (?,?)",correoAdmin,"qa-sintetica");
        long uid=jdbc.queryForObject("SELECT id FROM usuarios WHERE correo=?",Long.class,correoAdmin);
        usuarios.add(uid);
        jdbc.update("INSERT INTO perfiles(id,nombre,rol,barbero_id) VALUES (?,?,'admin',NULL)",uid,"QA administrador");
        var loginAdmin=mvc.perform(post("/api/sesion").with(csrf()).contentType("application/json")
                .content("""
                    {"correo":"%s","contrasena":"qa-sintetica","panel":"admin"}
                    """.formatted(correoAdmin))).andExpect(status().isOk()).andReturn();
        var loginBarbero=mvc.perform(post("/api/sesion").with(csrf()).contentType("application/json")
                .content("""
                    {"correo":"%s","contrasena":"qa-sintetica","panel":"barbero"}
                    """.formatted(correoA))).andExpect(status().isOk()).andReturn();
        var sesionAdmin=(org.springframework.mock.web.MockHttpSession)loginAdmin.getRequest().getSession(false);
        var sesionBarbero=(org.springframework.mock.web.MockHttpSession)loginBarbero.getRequest().getSession(false);
        assertNotNull(sesionAdmin); assertNotNull(sesionBarbero);
        assertNotEquals(sesionAdmin.getId(),sesionBarbero.getId());
        var mapper=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
        var v=servicio.solicitar(a(),rango(0,0));
        String lista=mvc.perform(get(ADMIN).session(sesionAdmin)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode original=null;
        for(var fila:mapper.readTree(lista)) if(fila.path("id").asLong()==v.id()) original=fila;
        assertNotNull(original);
        assertEquals(64,original.path("version").asText().length());
        var cuerpo=mapper.createObjectNode();
        cuerpo.put("barberoId",ids.getFirst()); cuerpo.put("fechaInicio",dia.toString());
        cuerpo.put("fechaFin",dia.plusDays(1).toString()); cuerpo.put("estado","aprobado");
        cuerpo.put("motivo","Editada desde administración"); cuerpo.set("original",original);
        mvc.perform(put(ADMIN+"/"+v.id()).session(sesionAdmin).with(csrf())
                .contentType("application/json").content(mapper.writeValueAsString(cuerpo)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("aprobado"));
        mvc.perform(put(ADMIN+"/"+v.id()).session(sesionAdmin).with(csrf())
                .contentType("application/json").content(mapper.writeValueAsString(cuerpo)))
                .andExpect(status().isConflict());
        mvc.perform(get(RUTA).session(sesionBarbero)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].motivo").value("Editada desde administración"))
                .andExpect(jsonPath("$[0].estado").value("aprobado"));
        mvc.perform(delete(RUTA+"/"+v.id()).session(sesionBarbero).with(csrf())).andExpect(status().isConflict());
        mvc.perform(get(ADMIN).session(sesionBarbero)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/sesion").session(sesionAdmin).with(csrf())).andExpect(status().isNoContent());
        assertTrue(sesionAdmin.isInvalid());
        mvc.perform(get(ADMIN)).andExpect(status().isUnauthorized());
    }

    @Test void impactoInclusivoMultiservicioRespuestaHttpYConservacion() throws Exception {
        long b = ids.getFirst(), otro = ids.getLast();
        dia = dia.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        String correo = UUID.randomUUID()+"@example.test";
        String nombre1 = "QA18 A "+UUID.randomUUID(), nombre2 = "QA18 B "+UUID.randomUUID();
        jdbc.update("INSERT INTO clientes(nombre,correo) VALUES ('Cliente QA',?)",correo);
        long cliente=jdbc.queryForObject("SELECT id FROM clientes WHERE correo=?",Long.class,correo);
        jdbc.update("INSERT INTO servicios(nombre,precio,duracion_minutos) VALUES (?,10.50,30),(?,20.75,30)",nombre1,nombre2);
        long s1=jdbc.queryForObject("SELECT id FROM servicios WHERE nombre=?",Long.class,nombre1);
        long s2=jdbc.queryForObject("SELECT id FROM servicios WHERE nombre=?",Long.class,nombre2);
        try {
            for (long id : ids) for (int d=0;d<7;d++) {
                jdbc.update("INSERT INTO horarios_barberos(barbero_id,dia_semana,hora_inicio,hora_fin,activo) VALUES (?,?,'09:00','19:00',1)",id,d);
            }
            for (Object[] caso : List.of(
                    new Object[]{b,-1,"pendiente"}, new Object[]{b,0,"pendiente"},
                    new Object[]{b,1,"cancelada"}, new Object[]{otro,2,"confirmada"},
                    new Object[]{b,3,"completada"}, new Object[]{b,4,"confirmada"},
                    new Object[]{b,5,"pendiente"})) {
                jdbc.update("""
                        INSERT INTO citas(cliente_id,barbero_id,servicio_id,fecha,hora_inicio,hora_fin,estado,
                            observaciones,recordatorio_enviado_en,recordatorio_bloqueado_en)
                        VALUES (?,?,?,?,'10:00','11:00',?,'QA conservar',CURRENT_TIMESTAMP(6),CURRENT_TIMESTAMP(6))
                        """,cliente,caso[0],s1,dia.plusDays((int)caso[1]),caso[2]);
                long cid=jdbc.queryForObject("SELECT id FROM citas WHERE cliente_id=? AND barbero_id=? AND fecha=?",
                        Long.class,cliente,caso[0],dia.plusDays((int)caso[1]));
                jdbc.update("INSERT INTO cita_servicios(cita_id,servicio_id,orden,precio,duracion_minutos) VALUES (?,?,1,10.50,30)",cid,s1);
                if ((int)caso[1]==0)
                    jdbc.update("INSERT INTO cita_servicios(cita_id,servicio_id,orden,precio,duracion_minutos) VALUES (?,?,2,20.75,30)",cid,s2);
            }
            var antes=jdbc.queryForList("SELECT * FROM citas WHERE cliente_id=? ORDER BY id",cliente);
            var detalles=jdbc.queryForList("SELECT cs.* FROM cita_servicios cs JOIN citas c ON c.id=cs.cita_id WHERE c.cliente_id=? ORDER BY cs.cita_id,cs.orden",cliente);
            assertEquals(7,antes.size()); assertEquals(8,detalles.size());
            assertEquals(2L,impacto.contar(b,dia,dia.plusDays(4)));
            assertEquals(1L,impacto.contar(b,dia,dia));
            assertEquals(1L,impacto.contar(b,dia.plusDays(4),dia.plusDays(4)));
            assertEquals(0L,impacto.contar(b,dia.plusDays(1),dia.plusDays(3)));
            assertEquals(1L,impacto.contar(otro,dia,dia.plusDays(4)));

            var mapper=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules();
            String alta=mapper.writeValueAsString(datos(b,0,4,"QA motivo reservado","aprobado",null));
            var respuesta=mvc.perform(post(ADMIN).with(user("admin").roles("ADMIN")).with(csrf())
                    .contentType("application/json").content(alta)).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.estado").value("aprobado"))
                    .andExpect(jsonPath("$.citasAfectadas").value(2))
                    .andExpect(jsonPath("$.version").isString()).andReturn().getResponse().getContentAsString();
            long id=mapper.readTree(respuesta).path("id").asLong();
            var original=admin.listar().stream().filter(x->x.id()==id).findFirst().orElseThrow();
            assertNull(original.citasAfectadas());
            assertEquals(original.version(),mapper.readTree(respuesta).path("version").asText());

            // La consulta pública no devuelve ni motivo ni conteo; el otro barbero sigue apto.
            for (LocalDate fecha : List.of(dia,dia.plusDays(4))) {
                String publico=mvc.perform(get("/api/publico/disponibilidad").param("fecha",fecha.toString()))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
                assertFalse(publico.contains("QA motivo reservado"));
                assertFalse(publico.contains("citasAfectadas"));
                var candidatos=mapper.readTree(publico).findValues("barberos").stream()
                        .flatMap(n->java.util.stream.StreamSupport.stream(n.spliterator(),false))
                        .map(n->n.path("id").asLong()).toList();
                assertFalse(candidatos.contains(b)); assertTrue(candidatos.contains(otro));
            }

            mvc.perform(put(ADMIN+"/"+id).with(user("admin").roles("ADMIN")).with(csrf())
                    .contentType("application/json").content(mapper.writeValueAsString(datos(otro,2,2,"movida","aprobado",original.conCitasAfectadas(999)))))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.citasAfectadas").value(1))
                    .andExpect(jsonPath("$.barberoId").value((int)otro))
                    .andExpect(jsonPath("$.fechaInicio").value(dia.plusDays(2).toString()))
                    .andExpect(jsonPath("$.fechaFin").value(dia.plusDays(2).toString()));
            var pendiente=admin.guardar(null,datos(b,0,4,null,"pendiente",null));
            assertNull(pendiente.citasAfectadas());
            String decision=mapper.writeValueAsString(new VacacionEstadoRequest("pendiente","aprobado",pendiente));
            mvc.perform(patch(ADMIN+"/"+pendiente.id()+"/estado").with(user("admin").roles("ADMIN")).with(csrf())
                    .contentType("application/json").content(decision))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.citasAfectadas").value(2));
            mvc.perform(patch(ADMIN+"/"+pendiente.id()+"/estado").with(user("admin").roles("ADMIN")).with(csrf())
                    .contentType("application/json").content(decision))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.citasAfectadas").doesNotExist());
            assertEquals(0L,admin.guardar(null,datos(b,10,10,null,"aprobado",null)).citasAfectadas());
            assertNull(admin.resolver(pendiente.id(),new VacacionEstadoRequest("aprobado","rechazado",null)).citasAfectadas());
            assertEquals(antes,jdbc.queryForList("SELECT * FROM citas WHERE cliente_id=? ORDER BY id",cliente));
            assertEquals(detalles,jdbc.queryForList("SELECT cs.* FROM cita_servicios cs JOIN citas c ON c.id=cs.cita_id WHERE c.cliente_id=? ORDER BY cs.cita_id,cs.orden",cliente));
        } finally {
            jdbc.update("DELETE FROM cita_servicios WHERE cita_id IN (SELECT id FROM citas WHERE cliente_id=?)",cliente);
            jdbc.update("DELETE FROM citas WHERE cliente_id=?",cliente);
            jdbc.update("DELETE FROM clientes WHERE id=?",cliente);
            jdbc.update("DELETE FROM servicios WHERE id IN (?,?)",s1,s2);
            for(long id:ids) jdbc.update("DELETE FROM horarios_barberos WHERE barbero_id=?",id);
        }
    }

    @Test void falloDeConteoRevierteAltaEdicionYDecision() {
        long b=ids.getFirst(), base=admin.pendientes();
        var pendiente=admin.guardar(null,datos(b,0,0,null,"pendiente",null));
        org.mockito.Mockito.doThrow(new org.springframework.dao.DataRetrievalFailureException("Fallo sintético del conteo"))
                .when(impacto).contar(org.mockito.ArgumentMatchers.eq(b),
                        org.mockito.ArgumentMatchers.any(LocalDate.class),org.mockito.ArgumentMatchers.any(LocalDate.class));
        assertThrows(org.springframework.dao.DataRetrievalFailureException.class,
                ()->admin.guardar(null,datos(b,2,2,null,"aprobado",null)));
        assertThrows(org.springframework.dao.DataRetrievalFailureException.class,
                ()->admin.guardar(pendiente.id(),datos(b,1,1,"no persistir","aprobado",pendiente)));
        assertThrows(org.springframework.dao.DataRetrievalFailureException.class,
                ()->admin.resolver(pendiente.id(),new VacacionEstadoRequest("pendiente","aprobado",pendiente)));
        var filas=servicio.listar(a());
        assertEquals(1,filas.size());
        assertEquals(pendiente.id(),filas.getFirst().id());
        assertEquals("pendiente",filas.getFirst().estado());
        assertEquals(dia,filas.getFirst().fechaInicio());
        assertNull(filas.getFirst().motivo());
        assertEquals(pendiente.creadoEn(),filas.getFirst().creadoEn());
        assertEquals(base+1,admin.pendientes());
    }

    @Test void reservaAntesDeAprobarCuentaYAprobacionAntesDeReservarBloquea() {
        long b=ids.getFirst();
        LocalDate lunes=dia.with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        LocalDate martes=lunes.plusDays(1);
        String nombreServicio="QA18 orden "+UUID.randomUUID(), correo=UUID.randomUUID()+"@example.test";
        jdbc.update("INSERT INTO servicios(nombre,precio,duracion_minutos) VALUES (?,10,30)",nombreServicio);
        long sid=jdbc.queryForObject("SELECT id FROM servicios WHERE nombre=?",Long.class,nombreServicio);
        try {
            for(int d:List.of(1,2)) jdbc.update("INSERT INTO horarios_barberos(barbero_id,dia_semana,hora_inicio,hora_fin,activo) VALUES (?,?,'09:00','19:00',1)",b,d);
            var v=admin.guardar(null,new VacacionAdminRequest(b,lunes,lunes,null,"pendiente",null));
            var primera=new ReservaRequest("Cliente Prueba",correo,List.of(sid),b,lunes,"10:00");
            reservas.crear(primera);
            assertEquals(1L,admin.resolver(v.id(),new VacacionEstadoRequest("pendiente","aprobado",v)).citasAfectadas());
            assertEquals(0L,admin.guardar(null,new VacacionAdminRequest(b,martes,martes,null,"aprobado",null)).citasAfectadas());
            var segunda=new ReservaRequest("Cliente Prueba",correo,List.of(sid),b,martes,"10:00");
            assertThrows(ResponseStatusException.class,()->reservas.crear(segunda));
            assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM citas WHERE barbero_id=?",Long.class,b));
        } finally {
            jdbc.update("DELETE FROM cita_servicios WHERE cita_id IN (SELECT id FROM citas WHERE barbero_id=?)",b);
            jdbc.update("DELETE FROM citas WHERE barbero_id=?",b);
            jdbc.update("DELETE FROM clientes WHERE correo=?",correo);
            jdbc.update("DELETE FROM horarios_barberos WHERE barbero_id=?",b);
            jdbc.update("DELETE FROM servicios WHERE id=?",sid);
        }
    }
}
