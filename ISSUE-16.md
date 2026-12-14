# Issue #16 — Vacaciones propias

Base: 44474cb46905f7424022d1144f67f4dc6d472e13. Alcance: panel personal, no administración ni impacto sobre citas.

## API
- GET /api/barbero/vacaciones: 200, arreglo ordenado por inicio descendente e ID.
- POST /api/barbero/vacaciones: 201, {fechaInicio,fechaFin,motivo}.
- DELETE /api/barbero/vacaciones/{id}: 204 si propia pendiente.
- Respuesta: {id,fechaInicio,fechaFin,motivo,estado,creadoEn}; fechas civiles ISO y auditoría UTC ISO-8601.
- 400 datos inválidos, 401 sin sesión (en escrituras CSRF puede ser rechazado antes), 403 rol/vínculo/CSRF, 404 inexistente o ajena, 409 cruce o resuelta. ErroresApi conserva formato común. Campos de identidad/estado externos no se consumen.

## Implementación
VacacionRequest y VacacionResponse son DTO. ValidacionVacaciones limita inicio a hoy Bogotá +365, fin a inicio +60 (inclusive) y normaliza espacios/motivo a NULL; máximo 120 puntos de código Unicode. VacacionPropiaService reutiliza búsqueda de barbero por correo de CitasRepository y el Clock de ConfiguracionLocal. VacacionRepository usa JDBC en la misma transacción JPA para SQL explícito, sin duplicar tabla ni entidad. MySQL genera ID y creado_en; la conexión existente usa UTC. No se modifica SQL ni el importador. El esquema final añade creado_en mediante ALTER y protege el padre con RESTRICT.

Escrituras READ_COMMITTED: resolver identidad, validar, bloquear padre con BarberoRepository.bloquear, revalidar vínculo, consultar cruce inclusivo con FOR UPDATE, insertar pendiente. Retirar usa DELETE condicionado por propietario, ID y estado; una lectura actual distingue 404 de 409. No hay bloqueo de fecha después del padre ni cambios en citas. #17 deberá tomar los mismos bloqueos, ordenar padres por ID si cambia el barbero, usar estado esperado y no adquirir fechas después del padre. #18 contará cabeceras sin alterar citas. DisponibilidadRepository ya filtra solo aprobado; no exponer motivo públicamente. El procedimiento histórico solicitar_vacaciones no se llama.

## Frontend
vacaciones-barbero.js consume api.js y la plantilla existente. Carga al autenticar, renderiza con textContent, evita doble envío, muestra errores por campo, confirma retirada, recarga tras éxito/conflicto y descarta respuestas de una sesión invalidada mediante AbortController y comprobación de identidad. sesion.js emite señales de invalidación y verificación; no cambia la autorización Spring Security. El módulo registra sus listeners antes de restaurar sesión y conserva el CSRF de esa sesión (no solicita otro para una acción de una pestaña antigua); un cambio de sesión invalida el token.

## QA
VacacionValidacionTest, VacacionMysqlTest y vacaciones-barbero.test.cjs cubren límites, normalización, persistencia, propiedad, permisos/CSRF, cruces, concurrencia y frontend. Workflow QA bloque C ejecuta Maven Wrapper con Java 21, MySQL 8.4 sintético y Node 22 para PR y main. Resultados deben comprobarse en Actions del commit correspondiente; no se consideran exitosos solo por existir. Pruebas MySQL requieren esquema barberia_test aislado y variables MYSQL_TEST_*; no usar datos reales. El issue no debe cerrarse hasta verificar criterios. La conexión local del agente no permite descargar dependencias ni acceder a MySQL; CI es el entorno de ejecución.

### Evidencia inicial de CI
- Commit 2744b82: [PR QA 49184404722](https://github.com/RickDslayer/lab_barberia/actions/runs/49184404722), 91 pruebas Java sin fallos ni omitidas en clean test y verify, y 12 pruebas JS aprobadas.
- [Push QA 49184384279](https://github.com/RickDslayer/lab_barberia/actions/runs/49184384279): 12 JS aprobadas, Java no ejecutado por fallo de descarga del wrapper. Se reforzó caché y reintentos en 97b9a96.
- Se añaden después una prueba de dos sesiones HTTP reales y otra de CSRF de pestaña desactualizada; su resultado debe consultarse en el último commit del PR.
