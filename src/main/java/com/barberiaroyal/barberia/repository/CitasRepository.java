package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Citas;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;

import java.util.List;

public interface CitasRepository extends JpaRepository<Citas, Long> {

    List<Citas> findByBarberos_IdOrderByIdAsc(Long barberoId);

    List<Citas> findByEstado(String estado);

    List<Citas> findByFecha(LocalDate fecha);

    @Query("SELECT c.id AS id, " +
            "c.fecha AS fecha, " +
            "c.hora_inicio AS horaInicio, " +
            "c.hora_fin AS horaFin, " +
            "c.estado AS estado, " +
            "c.cliente.nombre AS nombreCliente, " +
            "c.cliente.correo AS correoCliente, " +
            "c.servicio.nombre AS nombreServicioPrincipal " +
            "FROM Citas c ORDER BY c.id ASC")
    List<AgendaProjection> consultarAgenda();

    @Query(value = "SELECT s.nombre FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "WHERE cs.cita_id = :citaId " +
            "ORDER BY cs.orden, cs.servicio_id",
            nativeQuery = true)
    List<String> buscarServicios(@Param("citaId") Long citaId);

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
    List<AgendaProjection> consultarAgenda(@Param("ids") List<Long> ids);

    @Query(value = "SELECT cs.cita_id, s.nombre " +
            "FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "WHERE cs.cita_id IN (:ids) " +
            "ORDER BY cs.cita_id, cs.orden, cs.servicio_id",
            nativeQuery = true)
    List<Object[]> buscarServiciosPorCitas(
            @Param("ids") List<Long> ids);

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

    @Query(value = "SELECT p.barbero_id " +
            "FROM usuarios u " +
            "JOIN perfiles p ON u.id = p.id " +
            "WHERE u.correo = :correo " +
            "AND p.rol = 'barbero'",
            nativeQuery = true)
    Long buscarBarberoIdPorCorreo(@Param("correo") String correo);
}


