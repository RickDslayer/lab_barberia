# Issue #18 — Avisar citas afectadas por vacaciones

Base: 2718771caebce082e2cdcd17adf36ff44b64247a. Rama: feature/18-impacto-vacaciones.

## Contrato y arquitectura

POST /api/admin/vacaciones (201), PUT /api/admin/vacaciones/{id} y PATCH /api/admin/vacaciones/{id}/estado (200) mantienen campos y version del #17 y añaden citasAfectadas: número no negativo si el estado definitivo es aprobado; null si pendiente/rechazado. En GET listado es null (no recalcular ni presentar un dato histórico como actual). Ejemplo de respuesta aprobada, omitiendo campos no relevantes para el ejemplo: {"id":12,"barberoId":1,"estado":"aprobado","citasAfectadas":2}. Cero significa consulta realizada sin coincidencias. El conteo no participa en version ni en la comparación de original; no se consume ningún conteo enviado por el cliente. No hay endpoint nuevo ni modificación del DTO personal.

ImpactoVacacionesService.contar(long, LocalDate, LocalDate) delega en CitasRepository con parámetros nativos, COUNT(*) FROM citas WHERE barbero_id = :barberoId AND fecha BETWEEN :inicio AND :fin AND estado IN ('pendiente','confirmada'). El índice existente (barbero_id, fecha) cubre la búsqueda del intervalo. Sin JOIN de detalles ni filtro de hoy, sin escrituras en citas y sin cambios SQL.

VacacionAdminService calcula tras insertar/editar/resolver, bajo el bloqueo existente y READ_COMMITTED, incluyendo escrituras idempotentes aprobadas. Si falla el conteo se revierte la transacción. La reserva pública toma primero fecha y luego padre: si confirma primero, el conteo puede verla; si la aprobación confirma primero, la reserva revalida y se rechaza. No se toman bloqueos de fecha adicionales. Cancelación, finalización y reagendamiento pueden seguir otros protocolos, por lo que el resultado representa la lectura de ese momento y no una garantía de inmovilidad posterior. No se cambia #22.

vacaciones-admin.js consume la respuesta de api.js, verifica sesión, presenta cero/una/varias citas usando textContent, mantiene el aviso al refrescar y no consulta ni modifica citas. Se conservan CSRF, original, If-Match de eliminación, contador y manejo de 409. DisponibilidadRepository mantiene solo intervalos aprobados sin motivo.

## Verificación

VacacionMysqlTest amplía los escenarios sintéticos de MySQL con dos barberos, límites, fechas exteriores, cancelada, completada, dos servicios, cero, POST/PUT/PATCH, cambio de dueño, conflicto, disponibilidad pública y comparación íntegra de cabeceras/detalles. La carrera existente de reserva/aprobación comprueba también la cantidad. vacaciones-admin.test.cjs cubre avisos y ausencia de peticiones adicionales, error y sesión. El workflow QA bloque C ejecuta las suites previas y nuevas en MySQL 8.4, Java 21 y Node. Los resultados son los publicados por Actions para el commit correspondiente; no se certifican por la mera existencia de pruebas. No utilizar bases reales. No se ejecutó navegador real.

Se añaden pruebas unitarias parametrizadas del servicio de impacto, fallos sintéticos del conteo con spy para comprobar rollback de alta/edición/decisión contra MySQL, ambos órdenes deterministas de reserva y aprobación, y respuesta tardía de sesión invalidada. La edición prueba cambio simultáneo de propietario y fechas y descarta una cantidad manipulada en original. Un fallo al refrescar no elimina el aviso de una escritura confirmada.
