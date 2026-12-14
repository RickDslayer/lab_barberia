> **Issue #18:** consulta [ISSUE-18.md](ISSUE-18.md) para el impacto de vacaciones aprobadas, contrato, concurrencia y pruebas.
>
> **Issue #13:** consulta [ISSUE-13.md](ISSUE-13.md) para la configuración manual sin Flyway, variables externas y pruebas de este módulo.

# Barbería Royal — base frontend para Spring Boot

Java 21 · Spring Boot 3.5.16 · Maven Wrapper.

El proyecto conserva las tres interfaces originales, estilos e imagen. El JavaScript sólo controla la presentación (menús, iconos, animación, calendario visual, pestañas, modales y campos). Los formularios de inicio de sesión consultan Spring Boot. Los formularios de los módulos pendientes permanecen deshabilitados.

## Ejecutar
Instala MySQL Community Server **8.4 LTS** como servicio local. En Windows puedes usar el instalador MSI de MySQL Server y MySQL Configurator. Selecciona TCP/IP y el puerto 3306. En macOS o Linux, inicia el servicio de MySQL 8.4 con el gestor de tu instalación.

Abre MySQL Workbench o el cliente `mysql` como administrador y crea las bases locales.

```sql
CREATE DATABASE IF NOT EXISTS barberia CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS barberia_test CHARACTER SET utf8mb4;
```

1. Selecciona `barberia` y ejecuta [database/01_schema.sql](database/01_schema.sql). Si vas a ejecutar las pruebas, repite el script con `barberia_test` seleccionada. Ejecuta el esquema una sola vez por base vacía.
2. Ejecuta [database/03_user.sql](database/03_user.sql) para crear los usuarios y guarda las contraseñas aleatorias que devuelva MySQL. Si ya existen, puedes usar sus contraseñas actuales.
3. Para cargar datos de ejemplo, selecciona `barberia` y ejecuta [database/02_data.sql](database/02_data.sql).
4. Si tu base ya existía antes de integrar D-04 y B-02, ejecuta con ella seleccionada [database/05_bloqueos_fecha.sql](database/05_bloqueos_fecha.sql) y [database/06_jornadas_partidas.sql](database/06_jornadas_partidas.sql). Las bases nuevas ya los incluyen en `01_schema.sql`. Si la creaste con el esquema anterior de `barberia_royal`, ejecuta antes [database/04_actualizar_acceso.sql](database/04_actualizar_acceso.sql) o crea `barberia` desde cero.

5. Si tu instalación es anterior a la auditoría de C-01, revisa [database/07_unicidad_servicios.sql](database/07_unicidad_servicios.sql) antes de ejecutarlo una vez sobre cada base existente. No se necesita en bases nuevas. Si hay colisiones, detén la actualización y coordina su resolución; no borres ni renombres registros históricos.

6. Para instalaciones existentes con claves de barbero antiguas, revisar y aplicar [database/08_proteger_historial_barberos.sql](database/08_proteger_historial_barberos.sql) con respaldo, base correcta seleccionada y escrituras detenidas. No ejecutar 01_schema.sql sobre una base existente. Consulta [ISSUE-15.md](ISSUE-15.md) para el contrato, pruebas y reglas de concurrencia.

Abre `pom.xml` en IntelliJ con JDK 21. En la configuración de ejecución de `BarberiaApplication`, define `SPRING_DATASOURCE_PASSWORD` con la clave del usuario `barberia`. También puedes exportarla en tu terminal y ejecutar `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`). El perfil predeterminado `local` conecta a `127.0.0.1:3306/barberia`. Puedes ajustar `MYSQL_PORT` o proporcionar `SPRING_DATASOURCE_URL` y `SPRING_DATASOURCE_USERNAME` para otra instalación.

Para las pruebas define `MYSQL_TEST_PASSWORD` con la segunda clave y ejecuta `./mvnw test` (Windows: `mvnw.cmd test`). Las pruebas usan la base local `barberia_test` y su propio usuario. Si configuraste otro puerto o usuario de pruebas, define `MYSQL_TEST_PORT` o `MYSQL_TEST_USER`.

- http://localhost:8080/
- http://localhost:8080/admin.html
- http://localhost:8080/barbero.html

El backend se implementará por los responsables de los issues. En cada integración se deben quitar los bloqueos de envío correspondientes, conectar las rutas /api del mismo origen, mostrar datos y errores devueltos por el servidor y retirar los controles de vista previa.

Las plantillas HTML (template) conservan la estructura de tarjetas y filas dinámicas sin inventar registros. Los contenedores e IDs originales se conservan para la integración. Los valores de disponibilidad, total, duración, permisos, vacaciones y estados deben proceder de Spring Boot.

Node, datos JSON y SQL de Supabase ya no forman parte de esta base activa. Las referencias históricas se conservan en Git: https://github.com/RickDslayer/lab_barberia/tree/0f0c3a06d0a422788ff40d5b25304fb9bea3ecf6 . El acceso a la API y la importación de los datos históricos se implementan en sus respectivos issues.

## Importar una exportación de Supabase

Prepara una base local vacía con `database/01_schema.sql` antes de importar los CSV.

Exporta las ocho tablas públicas a CSV UTF-8 con sus nombres originales y encabezados. Guarda los CSV fuera del repositorio. Usa celdas vacías para nulos opcionales y marcas de tiempo con zona. Los perfiles conservan su UUID en `perfiles.uuid_origen` y se vinculan a una cuenta local sin contraseña ni correo hasta que se habilite su acceso.

```bash
python -m pip install -r database/requirements.txt
python database/importar.py /ruta/a/los/csv --base barberia
```

El directorio `database/ejemplo` contiene ocho CSV sintéticos para probar la carga y su repetición en una base de ensayo.

El importador usa las mismas variables de usuario, contraseña y puerto que el perfil local. Si una fila incumple una restricción del esquema, incluida la validación de citas contra horarios, vacaciones y cruces, o difiere de una fila local con la misma clave, la carga revierte toda la transacción e identifica la tabla y la clave. Al repetir la importación, las filas idénticas se contabilizan por separado. MySQL guarda las horas como `TIME` y conserva `24:00:00` para el fin de jornada.

## Habilitar el acceso local

Con las tablas ya creadas, añade temporalmente el perfil `alta-local` junto con `local` en IntelliJ. Define `BARBERIA_ALTA_CORREO`, `BARBERIA_ALTA_CLAVE` y `BARBERIA_ALTA_NOMBRE` y arranca la aplicación para crear la cuenta inicial de administración. Para habilitar un perfil importado, usa su `BARBERIA_ALTA_UUID` en lugar del nombre, junto con el correo y la clave de esa persona. La operación conserva las credenciales existentes. Retira el perfil de alta y las variables de aprovisionamiento de IntelliJ antes del siguiente arranque.

Las cuentas de este ejercicio usan contraseñas de prueba en texto plano. Para actualizar una base creada con la tarea A-02, ejecuta `database/04_actualizar_acceso.sql` con esa base seleccionada.

## Arranque sin servicios externos (A-06)

La aplicación solo necesita Spring Boot y el MySQL local: Node, `data/citas.json` y Supabase ya no participan en el arranque. Las pantallas consumen únicamente rutas `/api/...` del mismo servidor; `TransicionTests` lo comprueba sobre los archivos estáticos. Las fuentes de Google se cargan sin bloquear el render y, sin Internet, se usan las fuentes de reserva definidas en `css/styles.css`.

- **Adaptador común:** `js/api.js` expone `api.get/post/put/patch/delete`, añade el token CSRF y lanza `api.ApiError` con `status`, `codigo`, `mensaje` y `errores`. Los módulos nuevos deben usarlo en lugar de `fetch` directo.
- **Errores JSON:** toda la API responde los errores como `{"status", "codigo", "mensaje", "errores"}` (`ErroresApi`), incluidos 401/403 de seguridad y los avisos `SIGNAL 45000` de los triggers, que llegan como 409 con su mensaje.
- **Datos sintéticos:** `src/test/resources/datos/transicion.sql` incluye dos barberos con cuenta, los cuatro estados de cita, una cita multiservicio y otra sin detalle, con observaciones y recordatorios nulos y poblados.

Pendiente de las tareas que siguen abiertas para completar el recorrido sin Internet: reservar dos servicios y comprobante (B-03 a B-06, `submitBtn` y `previewTicket`), pedir/aprobar vacaciones (C-04/C-05, `vacSave` y `vacFormSave`).


### Vacaciones propias (#16)
Consulta [ISSUE-16.md](ISSUE-16.md) para los contratos, protocolo transaccional y pruebas. Utiliza el esquema existente de vacaciones; no requiere una migración adicional.

### Administración de vacaciones (#17)
Consulta [ISSUE-17.md](ISSUE-17.md) para los endpoints ADMIN, control de estado, contador y sincronización con el panel personal. No requiere una migración adicional. El cálculo de citas afectadas corresponde al #18.
