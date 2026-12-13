# C-03 / Issue #15 — Jornadas semanales

## Contrato

`PUT /api/admin/barberos/{id}/horario` requiere sesión ADMIN y CSRF. El cuerpo es un arreglo de días completos editados (no la semana completa obligatoriamente):

```json
[
  {"dia":1,"activo":true,"bloques":[{"inicio":"09:00","fin":"12:00"},{"inicio":"14:00","fin":"18:00"}]},
  {"dia":2,"activo":false,"bloques":[{"inicio":"09:00","fin":"19:00"}]}
]
```

La respuesta 200 usa el mismo listado de jornadas que GET /api/admin/barberos, incluyendo domingos importados:

```json
[
  {"diaSemana":1,"horaInicio":"09:00:00","horaFin":"12:00:00","activo":true},
  {"diaSemana":1,"horaInicio":"14:00:00","horaFin":"18:00:00","activo":true},
  {"diaSemana":2,"horaInicio":"09:00:00","horaFin":"19:00:00","activo":false}
]
```

El ejemplo supone que no existen otros días. Las horas de escritura usan HH:mm; 24:00 solo se permite al final. 400 valida estructura, día, horas, solapamientos y existencia de al menos un bloque activo en lunes-sábado en la semana resultante. 401/403 según sesión/CSRF, 404 por barbero inexistente, 409 por conflictos de persistencia/bloqueo. Errores conservan `{status,codigo,mensaje,errores}`.

## Persistencia y transacción

HorarioService valida estructura, bloquea el padre con BarberoRepository.bloquear, lee los horarios bajo FOR UPDATE, valida la combinación de días existentes y editados antes de escribir. HorarioRepository usa JDBC en la misma transacción Spring, sin otra entidad ni convertir TIME a LocalTime. Los minutos se usan para validar, no para cambiar el esquema. Se mantiene la clave única por barbero, día e inicio. Un bloque con el mismo inicio conserva su ID; únicamente se actualiza si cambia fin o activo. Se insertan bloques nuevos y se retiran los que se quitan explícitamente del día enviado. No se borra ni reescribe toda la semana. Un día omitido y sus registros históricos, incluidos domingos, quedan intactos. El procedimiento SQL histórico guardar_horario_barbero no se invoca.

Los bloques nuevos/modificados respetan media hora. El importador admite minutos fuera de cuadrícula, que se toleran si coinciden exactamente con un bloque existente. Si un día histórico tiene estados mixtos, el editor advierte y exige confirmación al editarlo; un día sin cambios no se envía. No se recortan horas históricas. El resumen del editor presenta primera entrada, última salida y número de bloques; se muestran todos los tramos por separado. Las horas de un día desactivado siguen siendo editables y se conservan. La jornada inicial 09:00–19:00 de lunes a sábado solo se propone para alta nueva.

## Concurrencia y módulos compartidos

- Reserva pública: fecha -> barbero -> servicios -> ocupación -> escritura. Se usa READ_COMMITTED y bloqueo de la fila del barbero antes de comprobar disponibilidad. Se revalida después de esperar al administrador.
- Administración de barberos, acceso y jornada: bloqueo de la fila del barbero antes de las escrituras dependientes. Las futuras vacaciones deben respetar ese mismo bloqueo. No adquirir fecha después del barbero.
- Reagendamiento (#22): conserva su regla deliberada de permitir citas fuera de la jornada; coordina fechas en orden cronológico y bloquea la cita. No se convierte en reserva pública ni se altera su contrato.
- Disponibilidad pública ya comprueba que la duración total encaje en un único bloque, filtra inactivos y excluye domingos, vacaciones aprobadas y ocupaciones. No se modifican citas existentes al editar jornada.
- La serialización evita pérdida de días omitidos; si dos administradores editan el mismo día, prevalece la última transacción válida. No se introduce control de versión de formularios.

## Integración del editor

barberos-admin.js es el único propietario del editor; ui.js conserva la apertura/cierre general. Se usa api.js (incluye CSRF). Primero POST/PUT del barbero, después PUT de días editados. Son dos transacciones independientes. Se conserva el ID antes del PUT; si falla, no se reconstruye el editor, se indica guardado parcial y el siguiente envío usa PUT sobre el mismo ID. Se refresca el listado y se notifica a admin.js y accesos-admin.js tras escritura del barbero, incluso si la jornada falla. No se reconstruye la interfaz general.

## Base de datos

01_schema.sql ya admite varios bloques y usa RESTRICT para las referencias de barbero en instalaciones nuevas. En instalaciones antiguas: detener escrituras, respaldar y aplicar, con la base correcta seleccionada, database/08_proteger_historial_barberos.sql después de las actualizaciones previas pertinentes. Detecta nombres reales de FK, conserva ON UPDATE y cambia solo ON DELETE a RESTRICT. Si una FK no se identifica inequívocamente, detenerse y revisar. Cada ALTER es atómico en InnoDB, no toda la serie DDL; no se borran filas ni se deshabilitan comprobaciones FK. No cambiar el índice uq_horario_bloque ni ejecutar un reinicio del esquema sobre datos existentes.

## QA

GitHub Actions (.github/workflows/horarios-qa.yml) usa MySQL 8.4 efímero y datos sintéticos, Java 21, Maven Wrapper y Node. Ejecuta clean test, verify, comprobación sintáctica y pruebas JS, incluidos los módulos anteriores; jsdom solo se instala para pruebas. HorarioServiceTest cubre validación y escrituras mínimas; HorarioMysqlTest cubre rollback real, bloqueo, permisos, recarga y disponibilidad; horarios-admin.test.cjs verifica ID de reintento, CSRF, días omitidos, resumen y preservación de horas. La migración se verifica sobre esquema nuevo y un esquema sintético separado con CASCADE/SET NULL. Consultar las ejecuciones reales del PR y del commit para confirmar resultados; no usar el mero número de archivos de prueba como certificado. No se han ejecutado scripts contra datos reales del equipo.

Se requiere comprobación visual manual del panel en un navegador real (las pruebas JS usan DOM simulado). El #14 queda abierto hasta que el equipo verifique sus propios criterios; #16–18 no se implementan aquí. Las contraseñas de la aplicación local en texto plano son una deuda preexistente fuera de este issue; no se modifica seguridad.
