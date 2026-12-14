# Issue #17 — Administración y resolución de vacaciones

Base: 1930146f69e6cf111812cc8735530e3553d1b33b. Rama: feature/17-vacaciones-admin. Complementa el #16; no implementa el cálculo de impacto del #18.

## Contratos HTTP
Solo ADMIN, mediante la configuración Spring Security existente. Escrituras con CSRF. GET /api/admin/vacaciones devuelve un arreglo ordenado por fecha inicial descendente, ID descendente. POST /api/admin/vacaciones devuelve 201. PUT /api/admin/vacaciones/{id} y PATCH /api/admin/vacaciones/{id}/estado devuelven 200. DELETE /api/admin/vacaciones/{id} devuelve 204. GET /api/admin/vacaciones/pendientes/conteo devuelve 200 y un objeto {"pendientes":5} (ejemplo, no dato real). Ejemplo POST/PUT:
```json
{"barberoId":1,"fechaInicio":"2026-12-20","fechaFin":"2026-12-27","motivo":"Vacaciones","estado":"aprobado"}
```
PATCH: {"estadoEsperado":"pendiente","estado":"aprobado"}. Las escrituras PUT/PATCH admiten adicionalmente original (la fila observada, que usa el panel), para comprobar también fechas, motivo, propietario y auditoría. DELETE admite estadoEsperado e If-Match opcionales; el panel envía ambos. La respuesta incluye version (huella SHA-256 de los valores persistidos); If-Match requiere esa huella entre comillas y devuelve 409 si no coincide. Sin original/If-Match se protege la concurrencia durante la petición; PATCH exige siempre estadoEsperado. No hay versión persistente monotónica: cambios que restauren exactamente todos los valores no son distinguibles.
Respuesta de alta/edición/resolución (ejemplo):
```json
{"id":12,"barberoId":1,"nombreBarbero":"Barbero de prueba","fechaInicio":"2026-12-20","fechaFin":"2026-12-27","motivo":"Vacaciones","estado":"aprobado","creadoEn":"2026-12-13T15:00:00Z"}
```
400 datos inválidos; 401 sin sesión (en escritura CSRF puede ser rechazado antes); 403 rol/CSRF; 404 inexistente o retirada concurrente; 409 solapamiento, estado observado obsoleto o conflicto transaccional. ErroresApi.cuerpo conserva {status,codigo,mensaje,errores}. Los campos id y creadoEn no se escriben desde datos del cliente.

## Reglas y persistencia
No se añade una tabla ni migración: se reutiliza vacaciones_barberos, FK RESTRICT y columna creado_en del esquema vigente. JOIN en listado, COUNT(*) de pendientes. ID y auditoría se generan en MySQL; edición conserva creado_en. Fechas civiles LocalDate, inclusivas, fin >= inicio, dentro del rango DATE de MySQL (años 1000–9999). Administración admite correcciones históricas y barberos existentes incluso inactivos; no hereda horizonte 365/60 del flujo personal. Estados exactos pendiente/aprobado/rechazado. Se permiten decisiones entre estados como en el frontend histórico, incluido volver a aprobar una rechazada; la comprobación de cruces entre pendientes y aprobadas excluye la fila propia, y las rechazadas no bloquean. Motivo opcional normalizado mediante ValidacionVacaciones, 120 puntos de código máximo; vacío a NULL.

## Concurrencia y seguridad
Escrituras READ_COMMITTED: leer registro, bloquear padre mediante BarberoRepository.bloquear, releer y comparar antes de cambiar; al mover, los dos padres se toman en orden ascendente. No adquirir bloqueo de fecha después de padre. Cruce inclusivo con FOR UPDATE, resolución UPDATE condicionado por id, propietario y estado esperado; decisión sin cambio devuelve fila actual tras comprobar estado. DELETE condicionado por propietario y estado, además de huella observada si se envía. Las operaciones sin cambios retornan la fila vigente bajo bloqueo, sin reescribirla. El #16 usa el mismo bloqueo y condición propia pendiente. Reserva pública toma fecha -> padre -> servicios -> ocupación -> escritura, revalida disponibilidad después del bloqueo. No se modifica ninguna cita; #22 conserva su comportamiento de reagendamiento existente. Disponibilidad expone solo los intervalos aprobados y no el motivo. No se cambia autenticación ni el manejo general de contraseñas.

## Frontend
vacaciones-admin.js usa plantillas existentes y es dueño del formulario, selector y contador. api.js permite pasar token capturado a PUT/PATCH; no se elimina CSRF. El monitor común sesion.js verifica identidad cada 15 segundos y al foco, se aprovecha para sondeo (conteo solo cuando modal cerrado). Recarga inmediata al abrir modal/pestaña o mutar, descarta respuestas de sesión anterior, evita envíos dobles, conserva datos de formulario en error 400 y recarga tras 409/404; error de conteo no se muestra como cero. El panel personal actualiza lista sin borrar el borrador y descarta lecturas anteriores a una escritura. Se conservan IDs de interfaz, textContent para datos privados.

## Punto de integración #18
Ampliar respuesta de guardar y resolver (alta/edición aprobadas, PATCH a aprobado) con citasAfectadas real, invocando ImpactoVacacionesService.contar dentro de la transacción tras persistir y antes de liberar el padre. Contar cabeceras pendientes o confirmadas con extremos inclusivos; nunca modificar las citas. La respuesta actual no contiene campo ficticio. Mostrar aviso en frontend tras recibir el resultado.

## QA
Se amplía VacacionMysqlTest con CRUD, contador, validaciones, carreras de resolución/retirada/movimiento/reserva, seguridad y rollback. vacaciones-admin.test.cjs cubre listado, selector, CSRF, estados, errores, doble envío y contador. vacaciones-barbero.test.cjs añade refresco conservando borrador. QA bloque C conserva todas las pruebas anteriores y añade comprobación sintáctica del nuevo módulo; ejecuta Maven clean test, verify, MySQL 8.4 y Node. Los resultados reales se consultan en Actions del commit/PR; no se certifica por la mera escritura de pruebas. No se ha ejecutado contra datos reales. La terminal aislada del agente no puede resolver github.com; se usa conector y CI.
