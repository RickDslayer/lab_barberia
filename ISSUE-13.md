# C-01 / Issue #13 — Administración de servicios

## Contrato y alcance

Java 21, Spring Boot 3.5.16, JPA y MySQL 8.4. Sin Flyway. El módulo no crea ni modifica citas. La sesión local y el rol ADMIN habilitan las acciones; las escrituras necesitan CSRF. El catálogo público conserva su contrato y excluye inactivos.

| Método | Ruta | Éxito |
|---|---|---|
| GET | `/api/admin/servicios` | 200, catálogo completo |
| POST | `/api/admin/servicios` | 201, servicio e ID, Location |
| PUT | `/api/admin/servicios/{id}` | 200, servicio actualizado |
| PATCH | `/api/admin/servicios/{id}/activo` | 200, servicio actualizado |
| DELETE | `/api/admin/servicios/{id}` | 204, sin cuerpo |

POST y PUT:
```json
{"nombre":"Corte clásico","precio":25000.50,"duracionMinutos":45,"descripcion":null,"icono":"scissors","activo":true}
```
La respuesta administrativa conserva `precio` numérico y añade `precioExacto` textual para edición sin pérdida. POST/PUT siguen aceptando el número JSON del ejemplo; el formulario envía el decimal textual del input para que Jackson lo convierta directamente a BigDecimal sin pasar por Number. PATCH: `{"activo":false}`. El cliente usa `api.js`, que obtiene el token en GET `/api/sesion/csrf` y conserva cookies de la sesión. Se mantiene el endpoint anterior GET `/api/admin/servicios/csrf` por compatibilidad.

Errores: 400 (campo inválido o JSON incorrecto), 401 (sin sesión; una escritura sin CSRF también puede devolver 403), 403 (rol no permitido o CSRF inválido), 404 (ID inexistente), 409 (nombre equivalente o FK que impide borrar). Formato común: `{"status":409,"codigo":"CONFLICT","mensaje":"Ya existe un servicio con ese nombre","errores":{"nombre":"Ya existe un servicio con ese nombre"}}`. El manejador local conserva la prioridad y reutiliza `ErroresApi.cuerpo`.

## Reglas e integridad

- Nombre normalizado: 3–60, espacios Unicode White_Space colapsados y sin espacio ASCII exterior. MySQL calcula una clave equivalente con ICU `[[:space:]]+`. `utf8mb4_0900_ai_ci` compara sin distinguir mayúsculas ni acentos; aplica sus equivalencias Unicode. No se renombra el nombre importado por generar esta clave. La consulta de duplicados usa esa clave y el índice único decide bajo concurrencia.
- Precio de edición entre 0 y 10.000.000, hasta dos decimales; `BigDecimal`. Almacenamiento definitivo `DECIMAL(30,12)` (también en detalles históricos). No se reduce precisión ni se redondean valores antiguos. El PUT sustituye todos los datos del catálogo. Si un precio importado tiene más de dos decimales, el formulario conserva su representación exacta y el DTO lo rechaza hasta que se introduzca deliberadamente un precio nuevo válido; no se redondea sin aviso. El PATCH de estado no sustituye precio.
- Duración entera 5–240; Jackson desactiva la conversión de decimales a enteros. Descripción opcional hasta 200; `TEXT` conserva importaciones. Icono nulo o uno de `ICONOS_SERVICIO` de `iconos.js`. Campos opcionales en blanco se convierten en NULL; `activo` obligatorio.
- `creado_en` queda bajo el default de MySQL y no se modifica en el servicio. `duracionMinutos` conserva `@Column(name="duracion_minutos")`.
- Se conservan las FK de `citas` y `cita_servicios`; `saveAndFlush`/`flush` permiten traducir los códigos MySQL 1062 y 1451 a 409. No se permite borrado en cascada desde el catálogo. Se pueden desactivar servicios referenciados.
- Las agendas consultan el nombre actual de los servicios y sus horas guardadas. El precio y duración cobrados permanecen en `cita_servicios`. Una cita importada sin detalles no contiene el precio histórico recuperable: no se reconstruye usando el precio actual. La duración de cabecera se puede obtener de las horas persistidas. No se cambia el contrato de las agendas.
- `servicios-admin.js` recarga el catálogo tras una escritura exitosa y emite `servicios:actualizados`; el PR #27 escucha el evento en `admin.js`, hace GET y conserva búsqueda, fecha y grupo (reinicia página). No altera citas.

## Instalación manual / actualización

Instalar MySQL Community Server 8.4 y JDK 21. Para instalaciones vacías crear `barberia` y `barberia_test` con utf8mb4, aplicar `database/01_schema.sql` a cada una, y ejecutar `database/03_user.sql` como administrador MySQL. `02_data.sql` es opcional para desarrollo; las pruebas usan datos sintéticos propios. Guardar las claves aleatorias fuera de Git. No ejecutar el esquema completo sobre una base existente.

Si la base ya existía, hacer copia de seguridad y parar las escrituras; coordinar el cambio de esquema con el responsable. Verificar que se aplicaron las actualizaciones anteriores que correspondan (04–06). Inspeccionar `SHOW CREATE TABLE servicios;` y ejecutar primero las dos consultas de auditoría de `database/07_unicidad_servicios.sql`. Si aparecen colisiones o longitudes normalizadas inválidas, detenerse: resolver con el equipo sin borrar ni renombrar automáticamente. Si no hay problemas, ejecutar el ALTER único de 07 una sola vez por base existente. En instalaciones nuevas ya está incorporado. El ALTER añade una columna generada e índices/constraint, no toca el nombre ni el precio original; InnoDB rechaza el ALTER si hay colisiones. Confirmar con `SHOW INDEX FROM servicios;` y `SHOW CREATE TABLE servicios;`. El importador conserva explícitamente sus columnas originales, y una colisión rechaza la carga transaccional en lugar de fusionar filas.

Variables reales (no incluyas contraseñas en Git): `SPRING_DATASOURCE_PASSWORD` requerida, `SPRING_DATASOURCE_USERNAME` (barberia), `MYSQL_PORT` (3306), `SPRING_DATASOURCE_URL` opcional. Para pruebas `MYSQL_TEST_PASSWORD`, `MYSQL_TEST_USER` (barberia_test), `MYSQL_TEST_PORT` (3306). El perfil por defecto es local; Hibernate usa `ddl-auto=validate`. Para aprovisionar cuenta inicial seguir el perfil `alta-local` descrito en README, luego retirarlo.

```bash
java -version
./mvnw -version
./mvnw -Dtest=ServicioIssue13Test,ServicioHttpTest test
./mvnw -Dtest=ServicioMysqlTest test
./mvnw clean test
./mvnw verify
node --test src/test/js/servicios-admin.test.cjs
./mvnw spring-boot:run
```
En Windows usar `mvnw.cmd`. Node es opcional para pruebas JS, no es dependencia de ejecución de la aplicación. Las pruebas MySQL apuntan a `127.0.0.1`, base `barberia_test`; nunca utilizar credenciales/base de desarrollo. Los fixtures con transacción revierten sus cambios; las pruebas concurrentes usan nombres sintéticos únicos y limpian sus propios registros. Eliminar manualmente solo sus datos QA si una interrupción externa evita el cleanup.

## Aceptación en navegador

Abrir `http://localhost:8080/admin.html` y autenticar como administrador. Abrir Servicios, crear, editar, activar/desactivar y borrar uno sin citas; confirmar valores, errores por campo y refresh de catálogo/agenda. Intentar duplicado con espacios Unicode, mayúsculas y acentos. Intentar borrar un servicio principal y otro que solo sea secundario: debe mostrarse 409 y alternativa de desactivación. Comparar `cita_servicios` antes y después de editar precio/duración; probar catálogo público y rol barbero. Reiniciar aplicación y comprobar persistencia. Probar sesión vencida, error de red, doble envío y error al recargar tras guardar. Probar importación sintética dos veces en una base vacía aislada.

## Seguridad (propuesta fuera de alcance)

El ejercicio almacena contraseñas de aplicación en texto plano, lo que no es apto para producción. Coordinar con responsable A-03/A-04: incorporar `PasswordEncoder` BCrypt, ampliar/verificar columna de hash, codificar nuevas credenciales, migrar contraseñas existentes mediante un proceso único controlado o exigir restablecimiento, eliminar accesos al valor plano y verificar login, alta, actualización, revocación y sesiones. No registrar valores ni reutilizar contraseñas reales. No se modifica autenticación ni se desactiva CSRF en esta rama. Revisar historial/archivos locales por secretos y rotar cualquier credencial real expuesta. La auditoría estática de los archivos del módulo no equivale a un escaneo completo del historial.
