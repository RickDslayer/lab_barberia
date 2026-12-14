package com.barberiaroyal.barberia.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.barberiaroyal.barberia.entity.Citas;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

public interface CitasRepository extends JpaRepository<Citas, Long> {

    // #18: contar cabeceras, no detalles multiservicio. Ambos extremos son inclusivos.
    @Query(value = """
            SELECT COUNT(*) FROM citas
            WHERE barbero_id = :barberoId AND fecha BETWEEN :inicio AND :fin
              AND estado IN ('pendiente', 'confirmada')
            """, nativeQuery = true)
    long contarAfectadasPorVacaciones(@Param("barberoId") long barberoId,
            @Param("inicio") LocalDate inicio, @Param("fin") LocalDate fin);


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
    // Convertimos las horas a texto para evitar cambios de zona horaria
    // y permitir que una cita termine a las 24:00.
    @Query(value = "SELECT c.id AS id, " +
            "c.fecha AS fecha, " +
            "CAST(c.hora_inicio AS CHAR) AS horaInicio, " +
            "CAST(c.hora_fin AS CHAR) AS horaFin, " +
            "c.estado AS estado, " +
            "cl.nombre AS nombreCliente, " +
            "cl.correo AS correoCliente, " +
            "s.nombre AS nombreServicioPrincipal " +
            "FROM citas c " +
            "JOIN clientes cl ON c.cliente_id = cl.id " +
            "JOIN servicios s ON c.servicio_id = s.id " +
            "WHERE c.id IN (:ids) " +
            "ORDER BY c.id ASC",
            nativeQuery = true)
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


    // Consultar únicamente las citas del barbero,
    // sin mostrar el correo del cliente.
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
            "ORDER BY c.id ASC",
            nativeQuery = true)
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


    // Comprobar si existen citas relacionadas con un cliente.
    boolean existsByCliente_Id(Long id);


    // Comprobar si existen citas relacionadas con un servicio.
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

    // D-04: Consultar los datos originales de la cita.
    // Las horas se convierten a segundos para calcular la duración.
    @Query(value = "SELECT fecha, " +
            "TIME_TO_SEC(hora_inicio), " +
            "TIME_TO_SEC(hora_fin), " +
            "estado, barbero_id " +
            "FROM citas WHERE id = :id",
            nativeQuery = true)
    List<Object[]> buscarDatosReprogramacion(
            @Param("id") Long id);


    // D-04: Actualizar el horario si la cita no ha sido modificada.
    // Solamente se modifican la fecha y las horas.
    @Modifying
    @Query(value = "UPDATE citas SET fecha = :fecha, " +
            "hora_inicio = SEC_TO_TIME(:inicio), " +
            "hora_fin = SEC_TO_TIME(:fin) " +
            "WHERE id = :id " +
            "AND estado IN ('pendiente', 'confirmada') " +
            "AND fecha = :fechaOriginal " +
            "AND TIME_TO_SEC(hora_inicio) = :inicioOriginal " +
            "AND TIME_TO_SEC(hora_fin) = :finOriginal",
            nativeQuery = true)
    int actualizarHorario(
            @Param("id") Long id,
            @Param("fecha") LocalDate fecha,
            @Param("inicio") int inicio,
            @Param("fin") int fin,
            @Param("fechaOriginal") LocalDate fechaOriginal,
            @Param("inicioOriginal") int inicioOriginal,
            @Param("finOriginal") int finOriginal);


    // D-04: Consultar citas ocupadas del mismo barbero,
    // excluyendo la cita que se quiere reagendar.
    @Query(value = "SELECT TIME_TO_SEC(hora_inicio), " +
            "TIME_TO_SEC(hora_fin) " +
            "FROM citas " +
            "WHERE barbero_id = :barberoId " +
            "AND fecha = :fecha " +
            "AND estado <> 'cancelada' " +
            "AND id <> :id",
            nativeQuery = true)
    List<Object[]> buscarHorariosOcupados(
            @Param("barberoId") Long barberoId,
            @Param("fecha") LocalDate fecha,
            @Param("id") Long id);


    // D-04: Consultar y bloquear la cita durante la reprogramación.
    @Query(value = "SELECT fecha, " +
            "TIME_TO_SEC(hora_inicio), " +
            "TIME_TO_SEC(hora_fin), " +
            "estado, barbero_id " +
            "FROM citas WHERE id = :id FOR UPDATE",
            nativeQuery = true)
    List<Object[]> buscarCitaParaActualizar(
            @Param("id") Long id);


    // D-04: Leer los horarios ocupados después de bloquear las fechas.
    @Query(value = "SELECT TIME_TO_SEC(hora_inicio), " +
            "TIME_TO_SEC(hora_fin) " +
            "FROM citas " +
            "WHERE barbero_id = :barberoId " +
            "AND fecha = :fecha " +
            "AND estado <> 'cancelada' " +
            "AND (:id IS NULL OR id <> :id) FOR UPDATE",
            nativeQuery = true)
    List<Object[]> buscarHorariosOcupadosParaActualizar(
            @Param("barberoId") Long barberoId,
            @Param("fecha") LocalDate fecha,
            @Param("id") Long id);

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

    boolean existsByBarberos_Id(Long barberoId);

    // B-03: alta de la reserva. Nativa porque la hora de fin puede ser 24:00 (LocalTime no lo admite)
    // y el trigger citas_antes_de_insertar revalida horario, vacaciones y cruces.
    @Modifying
    @Query(value = """
            INSERT INTO citas(cliente_id, barbero_id, servicio_id, fecha, hora_inicio, hora_fin, estado)
            VALUES (:cliente, :barbero, :servicio, :fecha, :inicio, SEC_TO_TIME(:fin), 'pendiente')
            """, nativeQuery = true)
    void insertarReserva(@Param("cliente") long cliente, @Param("barbero") long barbero,
                         @Param("servicio") long servicio, @Param("fecha") LocalDate fecha,
                         @Param("inicio") String inicio, @Param("fin") int finSegundos);

    // Se copian precio y duración para conservar lo que se cobró.
    @Modifying
    @Query(value = """
            INSERT INTO cita_servicios(cita_id, servicio_id, orden, precio, duracion_minutos)
            VALUES (:cita, :servicio, :orden, :precio, :duracion)
            """, nativeQuery = true)
    void insertarDetalle(@Param("cita") long cita, @Param("servicio") long servicio, @Param("orden") int orden,
                         @Param("precio") java.math.BigDecimal precio, @Param("duracion") int duracion);

    // Id generado por el último INSERT de esta conexión (la de la transacción en curso).
    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    Number ultimoIdInsertado();
}
