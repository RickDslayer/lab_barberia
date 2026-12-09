package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.entity.Citas;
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

        // Calculamos cuántos registros debemos saltar.
        int desplazamiento = (pagina - 1) * limite;

        // Consultamos los IDs aplicando filtros y paginación.
        List<Long> ids = citasRepository.buscarIdsCitas(
                limite, desplazamiento, estado, fecha, barberoId);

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

        // Lista que almacena todas las citas de la respuesta.
        List<Map<String, Object>> resultado = new ArrayList<>();

        // Recorremos las citas seleccionadas.
        for (AgendaProjection cita : citas) {

            // Mapa para guardar los datos de la cita.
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

            // Obtenemos los servicios del mapa anterior.
            List<String> servicios = serviciosPorCita.get(cita.getId());

            // Si no tiene servicios registrados,
            // recuperamos el servicio principal.
            if (servicios == null) {

                servicios = new ArrayList<>();

                servicios.add(cita.getNombreServicioPrincipal());
            }

            // Guardamos los servicios dentro de la cita.
            datos.put("servicios", servicios);

            // Agregamos la cita completa a la lista de resultados.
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

    public List<String> consultarServicios(Long citaId) {

        List<String> servicios = citasRepository.buscarServicios(citaId);

        if (servicios.isEmpty()) {

            Citas cita = citasRepository.findById(citaId).orElseThrow();

            return List.of(cita.getServicio().getNombre());
        }

        return servicios;
    }

    public List<Map<String, Object>> consultarAdmin(
            int pagina, int limite, String estado,
            LocalDate fecha, Long barberoId) {

        return consultarAgenda(
                pagina, limite, estado, fecha, barberoId, true);
    }
}