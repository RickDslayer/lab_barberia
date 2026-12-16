> **Issue #18:** consulta [ISSUE-18.md](ISSUE-18.md) para el impacto de vacaciones aprobadas, contrato, concurrencia y pruebas.
>
> **Issue #13:** consulta [ISSUE-13.md](ISSUE-13.md) para la configuración manual sin Flyway, variables externas y pruebas de este módulo.

# Barbería Royal — base frontend para Spring Boot

Java 21 · Spring Boot 3.5.16 · Maven Wrapper.

El proyecto conserva las tres interfaces originales, estilos e imagen. El JavaScript sólo controla la presentación (menús, iconos, animación, calendario visual, pestañas, modales y campos). Los formularios de inicio de sesión consultan Spring Boot. Los formularios de los módulos pendientes permanecen deshabilitados.

## Ejecutar
Instala MySQL Community Server **8.4 LTS** como servicio local. En Windows puedes usar el instalador MSI de MySQL Server y MySQL Configurator. Selecciona TCP/IP y el puerto 3306. En macOS o Linux, inicia el servicio de MySQL 8.4 con el gestor de tu instalación.

Abre MySQL Workbench o el cliente `mysql` como administrador y ejecuta cada archivo completo (en Workbench, el rayo «Execute»; no hace falta seleccionar una base antes).

1. Ejecuta [database/01_schema.sql](database/01_schema.sql). Crea la base `barberia`, la selecciona y crea sus tablas. Para las pruebas, cambia `barberia` por `barberia_test` en sus líneas `CREATE DATABASE` y `USE`, y ejecútalo otra vez.
2. Ejecuta [database/03_user.sql](database/03_user.sql) para crear los usuarios y guarda las contraseñas aleatorias que devuelva MySQL. Si ya existen, puedes usar sus contraseñas actuales.
3. Para cargar datos de ejemplo, ejecuta [database/02_data.sql](database/02_data.sql).
4. La carpeta `database` tiene solo tres scripts: esquema, datos y usuarios. `01_schema.sql` ya incluye todos los cambios de las tareas, así que no hay scripts de actualización. Si tu base se creó con una versión anterior del esquema, respáldala si necesitas sus datos, bórrala (`DROP DATABASE barberia;`) y repite los pasos 1 y 3. Si la base ya tiene tablas, `01_schema.sql` se detiene con un aviso antes de crear nada.

Abre `pom.xml` en IntelliJ con JDK 21 y ejecuta `BarberiaApplication` sin configurar variables: el perfil predeterminado `local` (`application-local.properties`) conecta a `localhost:3306/barberia` con el usuario `barberia` de `03_user.sql` y trae una clave JWT de desarrollo (la que firma los tokens de sesión). También puedes ejecutar `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`). Para otra instalación, las variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` y `BARBERIA_JWT_SECRET` (al menos 32 caracteres, por ejemplo `openssl rand -base64 48`) tienen prioridad sobre ese archivo. Esos valores de desarrollo son públicos en Git: fuera de tu equipo, define tus propias claves.

Para las pruebas define `MYSQL_TEST_PASSWORD` con la segunda clave y ejecuta `./mvnw test` (Windows: `mvnw.cmd test`). Las pruebas usan la base local `barberia_test` y su propio usuario, y una clave JWT de pruebas propia (`src/test/resources/config/application.properties`). Si configuraste otro puerto o usuario de pruebas, define `MYSQL_TEST_PORT` o `MYSQL_TEST_USER`.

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

`database/02_data.sql` ya crea una cuenta para cada panel, así que no hace falta configurar nada en IntelliJ:

| Panel | Correo | Contraseña |
| --- | --- | --- |
| `admin.html` | `admin@barberiaroyal.test` | `Admin12345` |
| `barbero.html` | `barbero@barberiaroyal.test` | `Barbero12345` (barbero Santiago López) |

Son cuentas de desarrollo: si la base se usa fuera de tu equipo, cambia sus contraseñas desde el panel (Accesos). Desde ese panel también se crean las cuentas de los demás barberos.

Opcional: para crear otra cuenta de administración sin usar SQL, añade temporalmente el perfil `alta-local` junto con `local` en IntelliJ. Define `BARBERIA_ALTA_CORREO`, `BARBERIA_ALTA_CLAVE` y `BARBERIA_ALTA_NOMBRE` y arranca la aplicación para crear la cuenta inicial de administración. Para habilitar un perfil importado, usa su `BARBERIA_ALTA_UUID` en lugar del nombre, junto con el correo y la clave de esa persona. La operación conserva las credenciales existentes. Retira el perfil de alta y las variables de aprovisionamiento de IntelliJ antes del siguiente arranque.

Las contraseñas se guardan como hash BCrypt, nunca en texto plano, y deben tener entre 8 y 72 caracteres. Si tu base tiene cuentas de una versión anterior con la contraseña en texto plano, la aplicación las cifra al arrancar y siguen entrando con la misma contraseña. El procedimiento `crear_acceso_barbero` de `01_schema.sql` guarda lo que recibe: lo normal es dar de alta las cuentas desde el panel (Accesos).

## Inicio de sesión con JWT

La sesión no se guarda en el servidor: se usa un JWT firmado con HS256, igual que en la demo de la clase 08 (Spring Security con `oauth2-resource-server`).

1. `POST /api/sesion` con `{"correo", "contrasena", "panel"}`. Spring Security comprueba la contraseña con BCrypt (`AuthenticationManager` + `DaoAuthenticationProvider` sobre `usuarios` y `perfiles`). Si coincide, la respuesta es `{"accessToken", "tokenType": "Bearer", "expiresIn", "perfil"}`. Responde 401 si el correo o la contraseña no coinciden y 403 si la cuenta no pertenece a ese panel.
2. Cada petición protegida envía `Authorization: Bearer <accessToken>`. El filtro valida la firma, el emisor (`barberia-royal`) y la caducidad antes de llegar al controller. El rol del token (`admin` o `barbero`) decide el acceso a `/api/admin/**` y `/api/barbero/**`. `GET /api/sesion` devuelve el perfil del token.
3. El token vive en la memoria de la pestaña (`js/api.js`), no en `localStorage`, `sessionStorage` ni cookies. Recargar o cerrar la pestaña, o pulsar «Cerrar sesión», lo descarta. Cada pestaña tiene su propia sesión.
4. El token caduca a los `BARBERIA_JWT_TTL_SECONDS` segundos (3600 por defecto, máximo 3600). Al caducar, el panel vuelve al formulario de acceso.

Sin cookie de sesión no hace falta CSRF: los endpoints `.../csrf` ya no existen. Donde `ISSUE-13.md` a `ISSUE-18.md` mencionan CSRF o la sesión HTTP, ahora se usa el token Bearer: sin token o con un token inválido la respuesta es 401, y con un rol que no corresponde, 403.

## Documentación de la API (Swagger)

Con el perfil `local`, abre http://localhost:8080/swagger-ui.html (la especificación OpenAPI en JSON está en `/v3/api-docs`). Los endpoints aparecen agrupados en Público, Sesión, Admin y Barbero; los que exigen token llevan candado.

Para probar una ruta protegida: ejecuta `POST /api/sesion` desde Swagger con una cuenta del panel correspondiente, copia el `accessToken` de la respuesta, pulsa **Authorize** y pégalo sin el prefijo `Bearer`.

Fuera del perfil `local`, Swagger está apagado y esas rutas responden 404. Para publicarlo en otro entorno, define `BARBERIA_SWAGGER=true`. La configuración está en `config/ConfiguracionOpenApi.java` y en las propiedades `springdoc.*` de `application.properties`.

## Arranque sin servicios externos (A-06)

La aplicación solo necesita Spring Boot y el MySQL local: Node, `data/citas.json` y Supabase ya no participan en el arranque. Las pantallas consumen únicamente rutas `/api/...` del mismo servidor; `TransicionTests` lo comprueba sobre los archivos estáticos. Las fuentes de Google se cargan sin bloquear el render y, sin Internet, se usan las fuentes de reserva definidas en `css/styles.css`.

- **Adaptador común:** `js/api.js` expone `api.get/post/put/patch/delete`, añade el JWT de la sesión (`Authorization: Bearer`) y lanza `api.ApiError` con `status`, `codigo`, `mensaje` y `errores`. Los módulos nuevos deben usarlo en lugar de `fetch` directo.
- **Errores JSON:** toda la API responde los errores como `{"status", "codigo", "mensaje", "errores"}` (`ErroresApi`), incluidos 401/403 de seguridad y los avisos `SIGNAL 45000` de los triggers, que llegan como 409 con su mensaje.
- **Datos sintéticos:** `src/test/resources/datos/transicion.sql` incluye dos barberos con cuenta, los cuatro estados de cita, una cita multiservicio y otra sin detalle, con observaciones y recordatorios nulos y poblados.

Pendiente de las tareas que siguen abiertas para completar el recorrido sin Internet: reservar dos servicios y comprobante (B-03 a B-06, `submitBtn` y `previewTicket`), pedir/aprobar vacaciones (C-04/C-05, `vacSave` y `vacFormSave`).


### Vacaciones propias (#16)
Consulta [ISSUE-16.md](ISSUE-16.md) para los contratos, protocolo transaccional y pruebas. Utiliza el esquema existente de vacaciones; no requiere una migración adicional.

### Administración de vacaciones (#17)
Consulta [ISSUE-17.md](ISSUE-17.md) para los endpoints ADMIN, control de estado, contador y sincronización con el panel personal. No requiere una migración adicional. El cálculo de citas afectadas corresponde al #18.
