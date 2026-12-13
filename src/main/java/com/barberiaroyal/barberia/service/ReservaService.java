package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.cita.ComprobanteDto;
import com.barberiaroyal.barberia.dto.cita.ComprobanteDto.Detalle;
import com.barberiaroyal.barberia.dto.cita.ReservaRequest;
import com.barberiaroyal.barberia.exception.TurnoOcupadoException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class ReservaService {
    private final JdbcTemplate jdbc;
    private final BloqueoFechaService bloqueos;
    private final OcupacionService ocupacion;
    private final DisponibilidadService disponibilidad;
    private final Clock reloj;

    public ReservaService(JdbcTemplate jdbc, BloqueoFechaService bloqueos, OcupacionService ocupacion,
                          DisponibilidadService disponibilidad, Clock reloj) {
        this.jdbc = jdbc;
        this.bloqueos = bloqueos;
        this.ocupacion = ocupacion;
        this.disponibilidad = disponibilidad;
        this.reloj = reloj;
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public ComprobanteDto crear(ReservaRequest datos) {
        String nombre = Objects.toString(datos.nombre(), "").strip().replaceAll("\\s+", " ");
        String correo = Objects.toString(datos.correo(), "").strip().toLowerCase(Locale.ROOT);
        if (nombre.length() < 5 || nombre.length() > 80 || !nombre.matches("[\\p{L}.'’-]+( [\\p{L}.'’-]+)+")
                || !nombre.matches(".*\\p{L}.* .*\\p{L}.*")) {
            throw invalido("Escribe nombre y apellido, entre 5 y 80 caracteres.");
        }
        if (correo.length() > 100 || !correo.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@.]{2,}")) {
            throw invalido("Escribe un correo válido de hasta 100 caracteres.");
        }
        if (datos.servicioIds() == null || datos.servicioIds().stream().anyMatch(Objects::isNull)) {
            throw invalido("Revisa los servicios.");
        }
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(datos.servicioIds()));
        if (ids.isEmpty() || ids.size() > 6) throw invalido("Elige de uno a seis servicios.");

        LocalDate fecha = datos.fecha();
        LocalDate hoy = LocalDate.now(reloj);
        if (fecha == null || fecha.isBefore(hoy) || fecha.isAfter(hoy.plusDays(100))
                || fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw invalido("Elige un día de lunes a sábado dentro de los próximos 100 días.");
        }
        if (datos.barberoId() == null || datos.hora() == null || !datos.hora().matches("([01]\\d|2[0-3]):(00|30)")) {
            throw invalido("Elige barbero y hora en intervalos de media hora.");
        }

        bloqueos.bloquear(fecha);
        // Fecha -> barbero -> servicios. Serializa con cambios de jornada, acceso y estado.
        var activos = jdbc.queryForList(
                "SELECT activo FROM barberos WHERE id = ? FOR UPDATE", Boolean.class, datos.barberoId());
        if (activos.isEmpty() || !Boolean.TRUE.equals(activos.getFirst())) {
            throw invalido("El barbero no está disponible para esa fecha y hora.");
        }
        List<Detalle> detalles = cargarServicios(ids);
        int minutos = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (Detalle detalle : detalles) {
            minutos += detalle.duracionMinutos();
            total = total.add(detalle.precio());
        }
        int inicio = LocalTime.parse(datos.hora()).toSecondOfDay();
        int fin = inicio + minutos * 60;
        if (ocupacion.hayCruce(datos.barberoId(), fecha, inicio, fin, null)) {
            throw new TurnoOcupadoException();
        }

        // Usamos las mismas jornadas, vacaciones y horas futuras que muestra el calendario.
        for (var franja : disponibilidad.dia(fecha, ids)) {
            if (!franja.inicio().equals(datos.hora())) continue;
            for (var barbero : franja.barberos()) {
                if (barbero.id() == datos.barberoId()) {
                    long cliente = guardarCliente(nombre, correo);
                    long cita = guardarCita(datos, cliente, fin, detalles);
                    return new ComprobanteDto(cita, nombre, barbero.nombre(), fecha, datos.hora(),
                            franja.fin(), minutos, total, detalles);
                }
            }
        }
        throw invalido("El barbero no está disponible para esa fecha y hora.");
    }

    private List<Detalle> cargarServicios(List<Long> ids) {
        List<Detalle> detalles = new ArrayList<>();
        for (long id : ids) {
            int orden = detalles.size() + 1;
            var filas = jdbc.query("""
                    SELECT nombre, precio, duracion_minutos FROM servicios
                    WHERE id = ? AND activo = 1 FOR SHARE
                    """, (fila, i) -> new Detalle(id, fila.getString(1), orden,
                    fila.getBigDecimal(2), fila.getInt(3)), id);
            if (filas.isEmpty()) throw invalido("Un servicio ya no está disponible.");
            detalles.add(filas.getFirst());
        }
        return detalles;
    }

    private long guardarCliente(String nombre, String correo) {
        // La clave única correo_normalizado evita crear dos clientes con el mismo correo.
        jdbc.update("""
                INSERT INTO clientes(nombre, correo) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
                """, nombre, correo);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private long guardarCita(ReservaRequest datos, long cliente, int fin, List<Detalle> detalles) {
        jdbc.update("""
                INSERT INTO citas(cliente_id, barbero_id, servicio_id, fecha, hora_inicio, hora_fin, estado)
                VALUES (?, ?, ?, ?, ?, SEC_TO_TIME(?), 'pendiente')
                """, cliente, datos.barberoId(), detalles.getFirst().id(), datos.fecha(), datos.hora() + ":00", fin);
        long cita = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        for (Detalle detalle : detalles) {
            jdbc.update("""
                    INSERT INTO cita_servicios(cita_id, servicio_id, orden, precio, duracion_minutos)
                    VALUES (?, ?, ?, ?, ?)
                    """, cita, detalle.id(), detalle.orden(), detalle.precio(), detalle.duracionMinutos());
        }
        return cita;
    }

    private ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
