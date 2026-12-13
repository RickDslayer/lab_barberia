package com.barberiaroyal.barberia.repository;

import com.barberiaroyal.barberia.entity.Citas;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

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

    // Tarea 2

    // Contar todas las citas.
    @Query("SELECT COUNT(c) FROM Citas c")
    Long contarTotalCitas();

    // Contar las citas pendientes y confirmadas.
    @Query("SELECT COUNT(c) FROM Citas c " +
            "WHERE c.estado IN ('pendiente', 'confirmada')")
    Long contarCitasActivas();

    // Contar las citas canceladas.
    @Query("SELECT COUNT(c) FROM Citas c " +
            "WHERE c.estado = 'cancelada'")
    Long contarCitasCanceladas();

    // Buscar citas por grupo, fecha y texto.
    @Query(value = "SELECT c.id FROM citas c " +
            "JOIN clientes cl ON c.cliente_id = cl.id " +
            "WHERE ((:grupo = 'activas' AND c.estado IN ('pendiente', 'confirmada')) " +
            "OR (:grupo = 'completadas' AND c.estado = 'completada') " +
            "OR (:grupo = 'canceladas' AND c.estado = 'cancelada')) " +

            "AND (:fecha IS NULL OR c.fecha = :fecha) " +

            "AND (:q IS NULL " +
            "OR cl.nombre LIKE CONCAT('%', :q, '%') " +
            "OR cl.correo LIKE CONCAT('%', :q, '%') " +

            "OR EXISTS (SELECT 1 FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "WHERE cs.cita_id = c.id " +
            "AND s.nombre LIKE CONCAT('%', :q, '%')) " +

            "OR (NOT EXISTS (SELECT 1 FROM cita_servicios cs " +
            "WHERE cs.cita_id = c.id) " +
            "AND EXISTS (SELECT 1 FROM servicios s " +
            "WHERE s.id = c.servicio_id " +
            "AND s.nombre LIKE CONCAT('%', :q, '%')))) " +

            "ORDER BY " +
            "CASE WHEN :grupo = 'activas' THEN c.fecha END ASC, " +
            "CASE WHEN :grupo = 'activas' THEN c.hora_inicio END ASC, " +
            "CASE WHEN :grupo <> 'activas' THEN c.fecha END DESC, " +
            "CASE WHEN :grupo <> 'activas' THEN c.hora_inicio END DESC, " +
            "c.id ASC " +
            "LIMIT 5 OFFSET :desplazamiento",
            nativeQuery = true)
    List<Long> buscarIdsPorGrupo(
            @Param("grupo") String grupo,
            @Param("fecha") LocalDate fecha,
            @Param("q") String q,
            @Param("desplazamiento") int desplazamiento);

    // Contar las citas de un grupo aplicando fecha y búsqueda.
    @Query(value = "SELECT COUNT(*) FROM citas c " +
            "JOIN clientes cl ON c.cliente_id = cl.id " +
            "WHERE ((:grupo = 'activas' AND c.estado IN ('pendiente', 'confirmada')) " +
            "OR (:grupo = 'completadas' AND c.estado = 'completada') " +
            "OR (:grupo = 'canceladas' AND c.estado = 'cancelada')) " +

            "AND (:fecha IS NULL OR c.fecha = :fecha) " +

            "AND (:q IS NULL " +
            "OR cl.nombre LIKE CONCAT('%', :q, '%') " +
            "OR cl.correo LIKE CONCAT('%', :q, '%') " +

            "OR EXISTS (SELECT 1 FROM cita_servicios cs " +
            "JOIN servicios s ON cs.servicio_id = s.id " +
            "WHERE cs.cita_id = c.id " +
            "AND s.nombre LIKE CONCAT('%', :q, '%')) " +

            "OR (NOT EXISTS (SELECT 1 FROM cita_servicios cs " +
            "WHERE cs.cita_id = c.id) " +
            "AND EXISTS (SELECT 1 FROM servicios s " +
            "WHERE s.id = c.servicio_id " +
            "AND s.nombre LIKE CONCAT('%', :q, '%'))))",
            nativeQuery = true)
    Long contarCitasPorGrupo(
            @Param("grupo") String grupo,
            @Param("fecha") LocalDate fecha,
            @Param("q") String q);

    // Tarea 3: Cancelar una cita pendiente o confirmada.
    @Transactional
    @Modifying
    @Query(value = "UPDATE citas " +
            "SET estado = 'cancelada' " +
            "WHERE id = :id " +
            "AND estado IN ('pendiente', 'confirmada')",
            nativeQuery = true)
    int cancelarCita(@Param("id") Long id);
}