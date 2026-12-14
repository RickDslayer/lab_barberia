package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.cita.ComprobanteDto;
import com.barberiaroyal.barberia.dto.cita.ComprobanteDto.Detalle;
import com.barberiaroyal.barberia.dto.cita.ReservaRequest;
import com.barberiaroyal.barberia.entity.Barberos;
import com.barberiaroyal.barberia.exception.TurnoOcupadoException;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.repository.ClienteRepository;
import com.barberiaroyal.barberia.repository.ServicioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class ReservaService {
    private final BarberoRepository barberos;
    private final ServicioRepository servicios;
    private final ClienteRepository clientes;
    private final CitasRepository citas;
    private final BloqueoFechaService bloqueos;
    private final OcupacionService ocupacion;
    private final DisponibilidadService disponibilidad;
    private final Clock reloj;

    public ReservaService(BarberoRepository barberos, ServicioRepository servicios, ClienteRepository clientes,
                          CitasRepository citas, BloqueoFechaService bloqueos, OcupacionService ocupacion,
                          DisponibilidadService disponibilidad, Clock reloj) {
        this.barberos = barberos;
        this.servicios = servicios;
        this.clientes = clientes;
        this.citas = citas;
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
        if (barberos.bloquear(datos.barberoId()).filter(Barberos::isActivo).isEmpty()) {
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
                    long cliente = clientes.guardar(nombre, correo);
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
            var servicio = servicios.compartirActivo(id)
                    .orElseThrow(() -> invalido("Un servicio ya no está disponible."));
            detalles.add(new Detalle(id, servicio.getNombre(), orden, servicio.getPrecio(), servicio.getDuracionMinutos()));
        }
        return detalles;
    }

    private long guardarCita(ReservaRequest datos, long cliente, int fin, List<Detalle> detalles) {
        citas.insertarReserva(cliente, datos.barberoId(), detalles.getFirst().id(), datos.fecha(), datos.hora() + ":00", fin);
        long cita = citas.ultimoIdInsertado().longValue();
        for (Detalle detalle : detalles) {
            citas.insertarDetalle(cita, detalle.id(), detalle.orden(), detalle.precio(), detalle.duracionMinutos());
        }
        return cita;
    }

    private ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
