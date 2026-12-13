package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.repository.AgendaProjection;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;

@Service
public class AgendaConsultaService {

    private final CitasRepository citasRepository;

    public AgendaConsultaService(CitasRepository citasRepository) {
        this.citasRepository = citasRepository;
    }

    private List<Map<String, Object>> consultarAgenda(
            int pagina, int limite, String estado,
            LocalDate fecha, Long barberoId, boolean esAdmin) {

        // Validamos la página.
        if (pagina < 1) {
            throw new IllegalArgumentException(
                    "La página debe ser mayor que cero");
        }

        // Validamos el límite de citas.
        if (limite < 1 || limite > 100) {
            throw new IllegalArgumentException(
                    "El límite debe estar entre 1 y 100");
        }

        int desplazamiento = (pagina - 1) * limite;

        // Consultamos los IDs aplicando filtros y paginación.
        List<Long> ids = citasRepository.buscarIdsCitas(
                limite, desplazamiento, estado, fecha, barberoId);

        return construirAgenda(ids, barberoId, esAdmin);
    }

    private List<Map<String, Object>> construirAgenda(
            List<Long> ids, Long barberoId, boolean esAdmin) {

        // Si no encontramos citas, retornamos una lista vacía.
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }

        // Consultamos los datos de las citas seleccionadas.
        List<AgendaProjection> citas;

        if (esAdmin) {
            citas = citasRepository.consultarAgenda(ids);
        } else {
            citas = citasRepository.consultarAgendaPropia(ids, barberoId);
        }

        // Consultamos todos los servicios de las citas seleccionadas.
        List<Object[]> filas = citasRepository.buscarServiciosPorCitas(ids);

        // Mapa para agrupar los servicios por ID de cita.
        Map<Long, List<String>> serviciosPorCita = new HashMap<>();

        // Recorremos las filas obtenidas de MySQL.
        for (Object[] fila : filas) {

            Long citaId = (Long) fila[0];
            String nombreServicio = (String) fila[1];

            // Si el ID no existe en el mapa, creamos una lista.
            if (!serviciosPorCita.containsKey(citaId)) {

                List<String> nuevaLista = new ArrayList<>();

                serviciosPorCita.put(citaId, nuevaLista);
            }

            // Obtenemos la lista correspondiente a la cita.
            List<String> listaServicios = serviciosPorCita.get(citaId);

            // Agregamos el nombre del servicio.
            listaServicios.add(nombreServicio);
        }

        // Tarea 2: Guardamos cada cita utilizando su ID como clave.
        Map<Long, AgendaProjection> citasPorId = new HashMap<>();

        for (AgendaProjection cita : citas) {
            citasPorId.put(cita.getId(), cita);
        }

        // Lista que almacena todas las citas de la respuesta.
        List<Map<String, Object>> resultado = new ArrayList<>();

        // Recorremos los IDs respetando el orden de MySQL.
        for (Long id : ids) {

            // Recuperamos los datos de la cita mediante su ID.
            AgendaProjection cita = citasPorId.get(id);

            // Si no encontramos la cita, pasamos al siguiente ID.
            if (cita == null) {
                continue;
            }

            Map<String, Object> datos = new HashMap<>();

            datos.put("id", cita.getId());
            datos.put("fecha", cita.getFecha());
            datos.put("horaInicio", cita.getHoraInicio());
            datos.put("horaFin", cita.getHoraFin());
            datos.put("estado", cita.getEstado());

            // Mapa para guardar los datos del cliente.
            Map<String, Object> cliente = new HashMap<>();

            cliente.put("nombre", cita.getNombreCliente());

            if (esAdmin) {
                cliente.put("correo", cita.getCorreoCliente());
            }

            datos.put("cliente", cliente);

            // Obtenemos los servicios de la cita.
            List<String> servicios = serviciosPorCita.get(cita.getId());

            // Si no tiene detalles, recuperamos el servicio principal.
            if (servicios == null) {

                servicios = new ArrayList<>();

                servicios.add(cita.getNombreServicioPrincipal());
            }

            datos.put("servicios", servicios);

            resultado.add(datos);
        }

        return resultado;
    }

    public List<Map<String, Object>> consultarPropia(
            int pagina, int limite, String estado,
            LocalDate fecha, String correo) {

        // Buscamos el ID del barbero utilizando su correo.
        Long barberoId = citasRepository.buscarBarberoIdPorCorreo(correo);

        // Comprobamos que el usuario tenga un barbero asociado.
        if (barberoId == null) {
            throw new IllegalArgumentException(
                    "El usuario no tiene un barbero asociado");
        }

        // Consultamos únicamente las citas de ese barbero.
        return consultarAgenda(
                pagina, limite, estado, fecha, barberoId, false);
    }

    public List<Map<String, Object>> consultarAdmin(
            int pagina, int limite, String estado,
            LocalDate fecha, Long barberoId) {

        return consultarAgenda(
                pagina, limite, estado, fecha, barberoId, true);
    }

    // Tarea 2: Obtener los totales globales de las citas.
    public Map<String, Object> consultarTotales() {

        Map<String, Object> totales = new HashMap<>();

        totales.put("total", citasRepository.contarTotalCitas());
        totales.put("activas", citasRepository.contarCitasActivas());
        totales.put("canceladas", citasRepository.contarCitasCanceladas());

        return totales;
    }

    // Tarea 2: Consultar las citas de un grupo.
    public Map<String, Object> consultarGrupo(
            String grupo, LocalDate fecha, String q, int pagina) {

        // Validamos la página.
        if (pagina < 1) {
            throw new IllegalArgumentException(
                    "La página debe ser mayor que cero");
        }

        // Cada página contiene un máximo de cinco citas.
        int desplazamiento = (pagina - 1) * 5;

        // Buscamos los IDs aplicando los filtros.
        List<Long> ids = citasRepository.buscarIdsPorGrupo(
                grupo, fecha, q, desplazamiento);

        // Reutilizamos el método de la tarea anterior.
        List<Map<String, Object>> filas =
                construirAgenda(ids, null, true);

        // Contamos todas las citas que cumplen los filtros.
        Long totalFilas = citasRepository.contarCitasPorGrupo(
                grupo, fecha, q);

        // Construimos la respuesta del grupo.
        Map<String, Object> resultado = new HashMap<>();

        resultado.put("filas", filas);
        resultado.put("pagina", pagina);
        resultado.put("totalFilas", totalFilas);

        return resultado;
    }
    // Tarea 2: Consultar el tablero administrativo.
    public Map<String, Object> consultarTableroAdmin(
            String grupo, LocalDate fecha, String q, int pagina) {

        // Validamos el grupo recibido.
        if (!"todas".equals(grupo)
                && !"activas".equals(grupo)
                && !"completadas".equals(grupo)
                && !"canceladas".equals(grupo)) {

            throw new IllegalArgumentException("Grupo no válido");
        }

        // Mapa para almacenar los grupos de citas.
        Map<String, Object> grupos = new HashMap<>();

        // Consultamos las citas activas.
        if (grupo.equals("todas") || grupo.equals("activas")) {

            grupos.put("activas",
                    consultarGrupo("activas", fecha, q, pagina));
        }

        // Consultamos las citas completadas.
        if (grupo.equals("todas") || grupo.equals("completadas")) {

            grupos.put("completadas",
                    consultarGrupo("completadas", fecha, q, pagina));
        }

        // Consultamos las citas canceladas.
        if (grupo.equals("todas") || grupo.equals("canceladas")) {

            grupos.put("canceladas",
                    consultarGrupo("canceladas", fecha, q, pagina));
        }

        // Construimos la respuesta completa del tablero.
        Map<String, Object> resultado = new HashMap<>();

        resultado.put("totales", consultarTotales());
        resultado.put("grupos", grupos);

        return resultado;
    }
}