package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.servicio.ServicioPublicoDTO;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Cita;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Jornada;
import com.barberiaroyal.barberia.repository.DisponibilidadRepository.Vacacion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class DisponibilidadService {

    private static final int PASO_MINUTOS = 30;
    private static final int MINUTOS_DIA = 24 * 60;

    public record Barbero(long id, String nombre) {}
    public record Franja(String inicio, String fin, List<Barbero> barberos) {}

    private record Agenda(List<Jornada> jornadas, List<Vacacion> vacaciones, List<Cita> citas) {}

    private final DisponibilidadRepository repositorio;
    private final CatalogoPublicoService catalogo;
    private final Clock reloj;

    public DisponibilidadService(DisponibilidadRepository repositorio, CatalogoPublicoService catalogo, Clock reloj) {
        this.repositorio = repositorio;
        this.catalogo = catalogo;
        this.reloj = reloj;
    }

    public List<LocalDate> calendario(YearMonth mes, List<Long> ids) {
        int duracion = duracionMinutos(ids);
        ZonedDateTime ahora = ZonedDateTime.now(reloj);
        LocalDate desde = mes.atDay(1);
        LocalDate hasta = mes.atEndOfMonth();
        if (hasta.isBefore(ahora.toLocalDate())) {
            return List.of();
        }
        if (desde.isBefore(ahora.toLocalDate())) {
            desde = ahora.toLocalDate();
        }

        Agenda agenda = consultarAgenda(desde, hasta);
        List<LocalDate> dias = new ArrayList<>();
        for (LocalDate fecha = desde; !fecha.isAfter(hasta); fecha = fecha.plusDays(1)) {
            if (!franjas(fecha, duracion, ahora, agenda).isEmpty()) {
                dias.add(fecha);
            }
        }
        return dias;
    }

    public List<Franja> dia(LocalDate fecha, List<Long> ids) {
        int duracion = duracionMinutos(ids);
        ZonedDateTime ahora = ZonedDateTime.now(reloj);
        if (fecha.isBefore(ahora.toLocalDate()) || fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return List.of();
        }
        return franjas(fecha, duracion, ahora, consultarAgenda(fecha, fecha));
    }

    private int duracionMinutos(List<Long> ids) {
        if (ids.isEmpty()) {
            return PASO_MINUTOS;
        }
        var duraciones = new HashMap<Long, Integer>();
        for (ServicioPublicoDTO servicio : catalogo.listarActivos()) {
            duraciones.put(servicio.id(), servicio.duracionMinutos());
        }
        int total = 0;
        for (Long id : ids) {
            Integer minutos = duraciones.remove(id);
            if (minutos == null) {
                throw new IllegalArgumentException("La selección contiene un servicio repetido, inactivo o inexistente.");
            }
            total += minutos;
        }
        return total;
    }

    private Agenda consultarAgenda(LocalDate desde, LocalDate hasta) {
        return new Agenda(repositorio.jornadasActivas(), repositorio.vacacionesAprobadas(desde, hasta),
                repositorio.citasOcupadas(desde, hasta));
    }

    private List<Franja> franjas(LocalDate fecha, int duracion, ZonedDateTime ahora, Agenda agenda) {
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {
            return List.of();
        }
        int dia = fecha.getDayOfWeek().getValue() % 7;
        int minutoActual = fecha.equals(ahora.toLocalDate()) ? ahora.getHour() * 60 + ahora.getMinute() : -1;
        var jornadas = agenda.jornadas().stream()
                .filter(jornada -> jornada.dia() == dia)
                .filter(jornada -> agenda.vacaciones().stream().noneMatch(vacacion ->
                        vacacion.barberoId() == jornada.barberoId()
                                && !fecha.isBefore(vacacion.inicio()) && !fecha.isAfter(vacacion.fin())))
                .toList();
        var citas = agenda.citas().stream().filter(cita -> cita.fecha().equals(fecha)).toList();

        List<Franja> resultado = new ArrayList<>();
        for (int inicio = 0; inicio <= MINUTOS_DIA - duracion; inicio += PASO_MINUTOS) {
            if (inicio <= minutoActual) {
                continue;
            }
            int fin = inicio + duracion;
            var barberos = new LinkedHashMap<Long, Barbero>();
            for (Jornada jornada : jornadas) {
                // MySQL TIME conserva los segundos y admite las 24:00 como fin del día.
                if (jornada.inicio() <= inicio * 60 && fin * 60 <= jornada.fin()
                        && !ocupado(citas, jornada.barberoId(), inicio * 60, fin * 60)) {
                    barberos.putIfAbsent(jornada.barberoId(), new Barbero(jornada.barberoId(), jornada.nombre()));
                }
            }
            if (!barberos.isEmpty()) {
                resultado.add(new Franja(hora(inicio), hora(fin), List.copyOf(barberos.values())));
            }
        }
        return resultado;
    }

    private boolean ocupado(List<Cita> citas, long barbero, int inicio, int fin) {
        return citas.stream().anyMatch(cita -> cita.barberoId() == barbero
                && OcupacionService.seCruzan(inicio, fin, cita.inicio(), cita.fin()));
    }

    private String hora(int minutos) {
        return String.format(Locale.ROOT, "%02d:%02d", minutos / 60, minutos % 60);
    }
}
