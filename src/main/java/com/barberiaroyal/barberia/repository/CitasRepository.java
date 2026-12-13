package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Citas;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.time.LocalDate;
import java.util.List;

public interface CitasRepository extends JpaRepository<Citas, Long> {

    // Buscar los IDs de las citas aplicando filtros y paginación.
    @Query(value = "SELECT id FROM citas " +
            "WHERE (:estado IS NULL OR estado = :estado) " +
            "AND (:fecha IS NULL OR fecha = :fecha) " +
            "AND (:barberoId IS NULL OR barbero_id = :barberoId) " +
            "ORDER BY id ASC " +
            "LIMIT :limite OFFSET :desplazamiento",
            nativeQuery = true)
    List<Long> buscarIdsCitas(
            @Param("limite") int limite,
            @Param("desplazamiento") int desplazamiento,
            @Param("estado") String estado,
            @Param("fecha") LocalDate fecha,
            @Param("barberoId") Long barberoId);

    // Consultar los datos de las citas para el administrador.
    @Query("SELECT c.id AS id, " +
            "c.fecha AS fecha, " +
            "c.hora_inicio AS horaInicio, " +
            "c.hora_fin AS horaFin, " +
            "c.estado AS estado, " +
            "c.cliente.nombre AS nombreCliente, " +
            "c.cliente.correo AS correoCliente, " +
            "c.servicio.nombre AS nombreServicioPrincipal " +
            "FROM Citas c " +
            "WHERE c.id IN :ids ORDER BY c.id ASC")
    List<AgendaProjection> consultarAgenda(
            @Param("ids") List<Long> ids);

    // Consultar todos los servicios de las citas seleccionadas.
    @Query(value = "SELECT cs.cita_id, s.nombre " +
            "FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "WHERE cs.cita_id IN (:ids) " +
            "ORDER BY cs.cita_id, cs.orden, cs.servicio_id",
            nativeQuery = true)
    List<Object[]> buscarServiciosPorCitas(
            @Param("ids") List<Long> ids);

    // Consultar únicamente las citas del barbero, sin correo del cliente.
    @Query("SELECT c.id AS id, " +
            "c.fecha AS fecha, " +
            "c.hora_inicio AS horaInicio, " +
            "c.hora_fin AS horaFin, " +
            "c.estado AS estado, " +
            "c.cliente.nombre AS nombreCliente, " +
            "c.servicio.nombre AS nombreServicioPrincipal " +
            "FROM Citas c " +
            "WHERE c.id IN :ids " +
            "AND c.barberos.id = :barberoId " +
            "ORDER BY c.id ASC")
    List<AgendaProjection> consultarAgendaPropia(
            @Param("ids") List<Long> ids,
            @Param("barberoId") Long barberoId);

    // Obtener el ID del barbero mediante su correo.
    @Query(value = "SELECT p.barbero_id " +
            "FROM usuarios u " +
            "JOIN perfiles p ON u.id = p.id " +
            "WHERE u.correo = :correo " +
            "AND p.rol = 'barbero'",
            nativeQuery = true)
    Long buscarBarberoIdPorCorreo(
            @Param("correo") String correo);

    boolean existsByCliente_Id(Long id);

    boolean existsByServicio_Id(Long id);

    // D-05: Contar todas las citas del barbero en una fecha.
    long countByBarberos_IdAndFecha(
            Long barberoId,
            LocalDate fecha);

    // D-05: Contar las citas según su estado.
    long countByBarberos_IdAndFechaAndEstado(
            Long barberoId,
            LocalDate fecha,
            String estado);

    // D-05: Consultar las citas personales aplicando filtros.
    @Query(value = "SELECT c.id FROM citas c " +
            "JOIN clientes cl ON c.cliente_id = cl.id " +
            "JOIN servicios s ON c.servicio_id = s.id " +
            "WHERE c.barbero_id = :barberoId " +
            "AND (:vista <> 'hoy' OR c.fecha = :hoy) " +
            "AND (:vista <> 'proximas' OR c.fecha > :hoy) " +
            "AND (:fecha IS NULL OR c.fecha = :fecha) " +
            "AND (:texto = '' " +
            "OR LOWER(cl.nombre) LIKE CONCAT('%', :texto, '%') " +
            "OR LOWER(s.nombre) LIKE CONCAT('%', :texto, '%') " +
            "OR EXISTS (" +
            "SELECT 1 FROM cita_servicios cs " +
            "JOIN servicios sv ON cs.servicio_id = sv.id " +
            "WHERE cs.cita_id = c.id " +
            "AND LOWER(sv.nombre) LIKE CONCAT('%', :texto, '%'))) " +
            "ORDER BY c.fecha ASC, c.hora_inicio ASC, c.id ASC",
            nativeQuery = true)
    List<Long> buscarIdsAgendaPersonal(
            @Param("barberoId") Long barberoId,
            @Param("vista") String vista,
            @Param("hoy") LocalDate hoy,
            @Param("fecha") LocalDate fecha,
            @Param("texto") String texto);

    // D-05: Consultar los servicios de las citas del barbero.
    @Query(value = "SELECT cs.cita_id, s.nombre " +
            "FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "JOIN citas c ON cs.cita_id = c.id " +
            "WHERE cs.cita_id IN (:ids) " +
            "AND c.barbero_id = :barberoId " +
            "ORDER BY cs.cita_id, cs.orden, cs.servicio_id",
            nativeQuery = true)
    List<Object[]> buscarServiciosAgendaPersonal(
            @Param("ids") List<Long> ids,
            @Param("barberoId") Long barberoId);

    // D-05: Consultar la agenda personal sin convertir las horas.
    @Query(value = "SELECT c.id AS id, " +
            "c.fecha AS fecha, " +
            "CAST(c.hora_inicio AS CHAR) AS horaInicio, " +
            "CAST(c.hora_fin AS CHAR) AS horaFin, " +
            "c.estado AS estado, " +
            "cl.nombre AS nombreCliente, " +
            "s.nombre AS nombreServicioPrincipal " +
            "FROM citas c " +
            "JOIN clientes cl ON c.cliente_id = cl.id " +
            "JOIN servicios s ON c.servicio_id = s.id " +
            "WHERE c.id IN (:ids) " +
            "AND c.barbero_id = :barberoId " +
            "ORDER BY c.fecha, c.hora_inicio, c.id",
            nativeQuery = true)
    List<AgendaPersonalProjection> consultarAgendaPersonal(
            @Param("ids") List<Long> ids,
            @Param("barberoId") Long barberoId);

    // D-06: Completar únicamente una cita propia y operable.
    @Modifying
    @Query(value = "UPDATE citas " +
            "SET estado = 'completada' " +
            "WHERE id = :id " +
            "AND barbero_id = :barberoId " +
            "AND estado IN ('pendiente', 'confirmada')",
            nativeQuery = true)
    int completarCitaPropia(
            @Param("id") Long id,
            @Param("barberoId") Long barberoId);

    // D-06: Verificar si la cita pertenece al barbero.
    boolean existsByIdAndBarberos_Id(
            Long id,
            Long barberoId);
}
