package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.AgendaPersonalProjection;
import com.barberiaroyal.barberia.repository.CitasRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@Service
public class AgendaPropiaService {

    private final CitasRepository citasRepository;
    private final Clock reloj;

    private static final int TAMANO_PAGINA = 5;

    public AgendaPropiaService(
            CitasRepository citasRepository,
            Clock reloj) {

        this.citasRepository = citasRepository;
        this.reloj = reloj;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listar(
            String correo,
            String vista,
            String texto,
            LocalDate fecha,
            int paginaPendientes,
            int paginaCompletadas,
            int paginaCanceladas) {

        // 1. Obtener el barbero mediante su correo.
        Long barberoId =
                citasRepository.buscarBarberoIdPorCorreo(correo);

        if (barberoId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "El usuario no tiene un barbero asociado");
        }

        // 2. Validar la vista seleccionada.
        if (!vista.equals("hoy")
                && !vista.equals("proximas")
                && !vista.equals("todas")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La vista seleccionada no es válida");
        }

        // 3. Validar las páginas.
        if (paginaPendientes < 1
                || paginaCompletadas < 1
                || paginaCanceladas < 1) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Las páginas deben ser mayores que cero");
        }

        // 4. Obtener la fecha actual usando el reloj de Bogotá.
        LocalDate hoy = LocalDate.now(reloj);

        // 5. Calcular las métricas antes de aplicar filtros.
        Map<String, Object> metricasHoy =
                calcularMetricas(barberoId, hoy);

        // 6. Preparar los filtros.
        String busqueda = "";

        if (texto != null) {
            busqueda = texto.trim().toLowerCase(Locale.ROOT);
        }

        // Los filtros de texto y fecha solo funcionan en Todas.
        if (!vista.equals("todas")) {
            busqueda = "";
            fecha = null;
        }

        // 7. Consultar los IDs de las citas personales.
        List<Long> ids =
                citasRepository.buscarIdsAgendaPersonal(
                        barberoId,
                        vista,
                        hoy,
                        fecha,
                        busqueda);

        List<AgendaPersonalProjection> citas = new ArrayList<>();

        Map<Long, List<String>> serviciosPorCita =
                new HashMap<>();

        if (!ids.isEmpty()) {

            // Consultar las citas sin convertir las horas.
            citas = citasRepository.consultarAgendaPersonal(
                    ids, barberoId);

            // Consultar los servicios asociados.
            List<Object[]> filas =
                    citasRepository.buscarServiciosAgendaPersonal(
                            ids, barberoId);

            for (Object[] fila : filas) {

                Long citaId = ((Number) fila[0]).longValue();
                String servicio = (String) fila[1];

                if (!serviciosPorCita.containsKey(citaId)) {

                    serviciosPorCita.put(
                            citaId, new ArrayList<>());
                }

                serviciosPorCita.get(citaId).add(servicio);
            }
        }

        // 8. Crear las listas de cada grupo.
        List<AgendaPersonalProjection> pendientes =
                new ArrayList<>();

        List<AgendaPersonalProjection> completadas =
                new ArrayList<>();

        List<AgendaPersonalProjection> canceladas =
                new ArrayList<>();

        // 9. Agrupar las citas según su estado.
        for (AgendaPersonalProjection cita : citas) {

            String estado = cita.getEstado();

            if (estado.equals("pendiente")
                    || estado.equals("confirmada")) {

                pendientes.add(cita);

            } else if (estado.equals("completada")) {

                completadas.add(cita);

            } else if (estado.equals("cancelada")) {

                canceladas.add(cita);
            }
        }

        // 10. Ordenar cronológicamente las citas.
        Comparator<AgendaPersonalProjection> orden =
                Comparator.comparing(
                                AgendaPersonalProjection::getFecha)
                        .thenComparing(
                                AgendaPersonalProjection::getHoraInicio)
                        .thenComparing(
                                AgendaPersonalProjection::getId);

        pendientes.sort(orden);
        completadas.sort(orden.reversed());
        canceladas.sort(orden.reversed());

        // 11. Paginar cada grupo de forma independiente.
        Map<String, Object> grupos = new LinkedHashMap<>();

        grupos.put("pendientes",
                crearGrupo(pendientes,
                        paginaPendientes, serviciosPorCita));

        grupos.put("completadas",
                crearGrupo(completadas,
                        paginaCompletadas, serviciosPorCita));

        grupos.put("canceladas",
                crearGrupo(canceladas,
                        paginaCanceladas, serviciosPorCita));

        // 12. Construir la respuesta final.
        Map<String, Object> respuesta = new LinkedHashMap<>();

        respuesta.put("vista", vista);
        respuesta.put("hoy", hoy);
        respuesta.put("metricasHoy", metricasHoy);
        respuesta.put("grupos", grupos);

        return respuesta;
    }

    // Calcular las estadísticas del día.
    private Map<String, Object> calcularMetricas(
            Long barberoId, LocalDate hoy) {

        long total = citasRepository
                .countByBarberos_IdAndFecha(barberoId, hoy);

        long pendientes = citasRepository
                .countByBarberos_IdAndFechaAndEstado(
                        barberoId, hoy, "pendiente");

        long confirmadas = citasRepository
                .countByBarberos_IdAndFechaAndEstado(
                        barberoId, hoy, "confirmada");

        long completadas = citasRepository
                .countByBarberos_IdAndFechaAndEstado(
                        barberoId, hoy, "completada");

        Map<String, Object> metricas = new LinkedHashMap<>();

        metricas.put("total", total);
        metricas.put("pendientes", pendientes + confirmadas);
        metricas.put("completadas", completadas);

        return metricas;
    }

    // Crear un grupo con su propia paginación.
    private Map<String, Object> crearGrupo(
            List<AgendaPersonalProjection> citas,
            int paginaSolicitada,
            Map<Long, List<String>> serviciosPorCita) {

        int total = citas.size();

        int totalPaginas =
                (int) Math.ceil((double) total / TAMANO_PAGINA);

        int pagina = Math.min(
                paginaSolicitada, Math.max(1, totalPaginas));

        int inicio = (pagina - 1) * TAMANO_PAGINA;

        int fin = Math.min(
                inicio + TAMANO_PAGINA, total);

        List<Map<String, Object>> filas = new ArrayList<>();

        for (int i = inicio; i < fin; i++) {

            AgendaPersonalProjection cita = citas.get(i);

            filas.add(convertirCita(cita, serviciosPorCita));
        }

        Map<String, Object> grupo = new LinkedHashMap<>();

        grupo.put("pagina", pagina);
        grupo.put("limite", TAMANO_PAGINA);
        grupo.put("total", total);
        grupo.put("totalPaginas", totalPaginas);
        grupo.put("filas", filas);

        return grupo;
    }

    // Convertir una cita al formato de respuesta de la agenda.
    private Map<String, Object> convertirCita(
            AgendaPersonalProjection cita,
            Map<Long, List<String>> serviciosPorCita) {

        Map<String, Object> datos = new LinkedHashMap<>();

        datos.put("id", cita.getId());
        datos.put("fecha", cita.getFecha());
        datos.put("horaInicio", cita.getHoraInicio());
        datos.put("horaFin", cita.getHoraFin());
        datos.put("estado", cita.getEstado());

        Map<String, Object> cliente = new LinkedHashMap<>();

        cliente.put("nombre", cita.getNombreCliente());

        datos.put("cliente", cliente);

        List<String> servicios =
                serviciosPorCita.get(cita.getId());

        if (servicios == null || servicios.isEmpty()) {

            servicios = new ArrayList<>();

            servicios.add(cita.getNombreServicioPrincipal());
        }

        datos.put("servicios", servicios);

        return datos;
    }
}