package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.barberiaroyal.barberia.dto.cita.HorarioOriginal;
import org.springframework.transaction.annotation.Transactional;
import java.time.format.DateTimeParseException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ReprogramacionService {

    private final CitasRepository citasRepository;
    private final BloqueoFechaService bloqueoFechaService;

    public ReprogramacionService(
            CitasRepository citasRepository,
            BloqueoFechaService bloqueoFechaService) {

        this.citasRepository = citasRepository;
        this.bloqueoFechaService = bloqueoFechaService;
    }

    // Consultar los horarios disponibles para reagendar.
    public List<Map<String, String>> opciones(Long id, LocalDate fecha) {

        // 1. Obtener los datos originales de la cita.
        List<Object[]> datos =
                citasRepository.buscarDatosReprogramacion(id);

        if (datos.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "La cita no existe");
        }

        Object[] cita = datos.get(0);

        int inicioOriginal = ((Number) cita[1]).intValue();
        int finOriginal = ((Number) cita[2]).intValue();
        String estado = (String) cita[3];
        Long barberoId = ((Number) cita[4]).longValue();

        // 2. Validar el estado de la cita.
        if (!estado.equals("pendiente") &&
                !estado.equals("confirmada")) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La cita no se puede reagendar");
        }

        // 3. Calcular la duración original en segundos.
        int duracion = finOriginal - inicioOriginal;

        if (inicioOriginal < 0 || finOriginal > 86400 ||
                duracion <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La duración original no es válida");
        }

        // 4. Obtener la fecha y hora actual de Colombia.
        LocalDateTime ahora = LocalDateTime.now(
                ZoneId.of("America/Bogota"));

        // 5. Validar la fecha seleccionada.
        if (fecha == null ||
                fecha.isBefore(ahora.toLocalDate()) ||
                fecha.getDayOfWeek() == DayOfWeek.SUNDAY) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha seleccionada no es válida");
        }

        // 6. Buscar las citas ocupadas del mismo barbero.
        List<Object[]> ocupados =
                citasRepository.buscarHorariosOcupados(
                        barberoId, fecha, id);

        List<Map<String, String>> disponibles =
                new ArrayList<>();

        // 7. Generar horarios cada 30 minutos.
        for (int inicio = 0; inicio < 86400; inicio += 1800) {

            int fin = inicio + duracion;

            // La cita no puede terminar después de las 24:00.
            if (fin > 86400) {
                continue;
            }

            LocalDateTime fechaHora =
                    fecha.atTime(LocalTime.ofSecondOfDay(inicio));

            // El horario debe ser futuro.
            if (!fechaHora.isAfter(ahora)) {
                continue;
            }

            // 8. Comprobar si existe un cruce.
            if (!hayCruce(inicio, fin, ocupados)) {

                disponibles.add(Map.of(
                        "inicio", formatearHora(inicio),
                        "fin", formatearHora(fin)
                ));
            }
        }

        return disponibles;
    }

    // Verificar si el nuevo horario cruza otra cita.
    private boolean hayCruce(int inicio, int fin,
                             List<Object[]> ocupados) {

        for (Object[] horario : ocupados) {

            int inicioOcupado =
                    ((Number) horario[0]).intValue();

            int finOcupado =
                    ((Number) horario[1]).intValue();

            if (inicio < finOcupado &&
                    fin > inicioOcupado) {
                return true;
            }
        }

        return false;
    }

    // Convertir segundos a una hora, incluyendo las 24:00.
    private String formatearHora(int segundos) {

        int horas = segundos / 3600;
        int minutos = (segundos % 3600) / 60;
        int resto = segundos % 60;

        if (resto != 0) {
            return String.format("%02d:%02d:%02d",
                    horas, minutos, resto);
        }

        return String.format("%02d:%02d", horas, minutos);
    }

    // D-04: Reagendar una cita conservando su duración original.
    @Transactional
    public Map<String, Object> reagendar(
            Long id,
            LocalDate fecha,
            String hora,
            HorarioOriginal original) {

        // 1. Validar los datos recibidos.
        if (fecha == null || hora == null ||
                original == null || original.getFecha() == null ||
                original.getInicio() == null ||
                original.getFin() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Faltan datos para reagendar la cita");
        }

        // 2. Convertir las horas a segundos.
        int inicioNuevo = convertirSegundos(hora);

        int inicioOriginal =
                convertirSegundos(original.getInicio());

        int finOriginal =
                convertirSegundos(original.getFin());

        // 3. Validar que el inicio sea cada 30 minutos.
        if (inicioNuevo >= 86400 || inicioNuevo % 1800 != 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La hora debe comenzar cada 30 minutos");
        }

        // 4. Validar que la fecha y hora sean futuras.
        LocalDateTime ahora = LocalDateTime.now(
                ZoneId.of("America/Bogota"));

        LocalDateTime nuevoHorario = fecha.atTime(
                LocalTime.ofSecondOfDay(inicioNuevo));

        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY ||
                !nuevoHorario.isAfter(ahora)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La fecha o la hora no es válida");
        }

        // 5. Bloquear la fecha original y la nueva.
        bloqueoFechaService.bloquearFechas(
                original.getFecha(), fecha);

        // 6. Consultar y bloquear la cita.
        List<Object[]> datos =
                citasRepository.buscarCitaParaActualizar(id);

        if (datos.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "La cita no existe");
        }

        Object[] cita = datos.get(0);

        LocalDate fechaActual =
                LocalDate.parse(cita[0].toString());

        int inicioActual = ((Number) cita[1]).intValue();
        int finActual = ((Number) cita[2]).intValue();

        String estado = (String) cita[3];

        Long barberoId = ((Number) cita[4]).longValue();

        // 7. Comprobar que la cita pueda reagendarse.
        if (!estado.equals("pendiente") &&
                !estado.equals("confirmada")) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La cita no se puede reagendar");
        }

        // 8. Detectar modificaciones simultáneas.
        if (!fechaActual.equals(original.getFecha()) ||
                inicioActual != inicioOriginal ||
                finActual != finOriginal) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La cita fue modificada por otro usuario");
        }

        // 9. Conservar la duración persistida en MySQL.
        int duracion = finActual - inicioActual;

        if (inicioActual < 0 || finActual > 86400 ||
                duracion <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La duración original no es válida");
        }

        int finNuevo = inicioNuevo + duracion;

        if (finNuevo > 86400) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cita no puede terminar después de las 24:00");
        }

        // 10. Consultar nuevamente los horarios ocupados.
        List<Object[]> ocupados =
                citasRepository.buscarHorariosOcupadosParaActualizar(
                        barberoId, fecha, id);

        // 11. Verificar que no exista un cruce.
        if (hayCruce(inicioNuevo, finNuevo, ocupados)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "TURNO_OCUPADO");
        }

        // 12. Revalidar el futuro después de esperar los bloqueos.
        if (!nuevoHorario.isAfter(LocalDateTime.now(
                ZoneId.of("America/Bogota")))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El horario seleccionado ya pasó");
        }

        // 13. Actualizar únicamente el horario.
        int filas = citasRepository.actualizarHorario(
                id,
                fecha,
                inicioNuevo,
                finNuevo,
                fechaActual,
                inicioActual,
                finActual);

        if (filas != 1) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se pudo actualizar la cita");
        }

        // 14. Devolver el nuevo horario.
        return Map.of(
                "id", id,
                "fecha", fecha.toString(),
                "inicio", formatearHora(inicioNuevo),
                "fin", formatearHora(finNuevo),
                "estado", estado
        );
    }

    // Convertir una hora a segundos, permitiendo las 24:00.
    private int convertirSegundos(String hora) {

        if (hora.equals("24:00") ||
                hora.equals("24:00:00")) {

            return 86400;
        }

        try {

            return LocalTime.parse(hora).toSecondOfDay();

        } catch (DateTimeParseException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Formato de hora incorrecto");
        }
    }
}