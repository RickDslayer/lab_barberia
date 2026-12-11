> **Issue #13:** consulta [ISSUE-13.md](ISSUE-13.md) para la configuración manual sin Flyway, variables externas y pruebas de este módulo. Las instrucciones antiguas de Flyway que pudieran aparecer debajo no aplican a esta versión.

# Barbería Royal — base frontend para Spring Boot

Java 21 · Spring Boot 3.5.16 · Maven Wrapper.

El proyecto conserva las tres interfaces originales, estilos e imagen. El JavaScript sólo controla la presentación (menús, iconos, animación, calendario visual, pestañas, modales y campos). No hay autenticación, API, datos simulados, almacenamiento, validación ni reglas de negocio en el navegador. Los botones de envío están deshabilitados y los formularios no se envían. Las vistas de panel se abren mediante un control explícito de vista previa, no mediante un inicio de sesión simulado. No se deben ingresar credenciales reales.

## Ejecutar
Instala MySQL Community Server **8.4 LTS** como servicio local. En Windows puedes usar el instalador MSI de MySQL Server y MySQL Configurator. Selecciona TCP/IP y el puerto 3306. En macOS o Linux, inicia el servicio de MySQL 8.4 con el gestor de tu instalación.

Abre MySQL Workbench o el cliente `mysql` como administrador. En cada equipo, ejecuta estas sentencias una vez sustituyendo las dos contraseñas de ejemplo por claves locales diferentes.

```sql
CREATE DATABASE IF NOT EXISTS barberia CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS barberia_test CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'barberia'@'localhost' IDENTIFIED BY 'CAMBIA_CLAVE_LOCAL';
CREATE USER IF NOT EXISTS 'barberia_test'@'localhost' IDENTIFIED BY 'CAMBIA_CLAVE_PRUEBAS';
GRANT ALL ON barberia.* TO 'barberia'@'localhost';
GRANT ALL ON barberia_test.* TO 'barberia_test'@'localhost';
```

Abre `pom.xml` en IntelliJ con JDK 21. En la configuración de ejecución de `BarberiaApplication`, define `SPRING_DATASOURCE_PASSWORD` con la clave del usuario `barberia`. También puedes exportarla en tu terminal y ejecutar `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`). El perfil predeterminado `local` conecta a `127.0.0.1:3306/barberia`. Puedes ajustar `MYSQL_PORT` o proporcionar `SPRING_DATASOURCE_URL` y `SPRING_DATASOURCE_USERNAME` para otra instalación.

Flyway crea la tabla de servicios en el primer arranque y registra la versión en `flyway_schema_history`. Para probar las pantallas con un servicio sintético, puedes ejecutar `src/test/resources/datos/servicio_prueba.sql` en la base de desarrollo. Un error de conexión indica que se debe revisar el servicio y el puerto. Ante «Access denied», revisa el usuario, la contraseña y los permisos. Los errores de Flyway identifican la migración afectada.

Para las pruebas define `MYSQL_TEST_PASSWORD` con la segunda clave y ejecuta `./mvnw test` (Windows: `mvnw.cmd test`). Las pruebas usan la base local `barberia_test` y su propio usuario. Si configuraste otro puerto o usuario de pruebas, define `MYSQL_TEST_PORT` o `MYSQL_TEST_USER`.

- http://localhost:8080/
- http://localhost:8080/admin.html
- http://localhost:8080/barbero.html

El backend se implementará por los responsables de los issues. En cada integración se deben quitar los bloqueos de envío correspondientes, conectar las rutas /api del mismo origen, mostrar datos y errores devueltos por el servidor y retirar los controles de vista previa.

Las plantillas HTML (template) conservan la estructura de tarjetas y filas dinámicas sin inventar registros. Los contenedores e IDs originales se conservan para la integración. Los valores de disponibilidad, total, duración, permisos, vacaciones y estados deben proceder de Spring Boot.

Node, datos JSON y SQL de Supabase ya no forman parte de esta base activa. Las referencias históricas se conservan en Git: https://github.com/RickDslayer/lab_barberia/tree/0f0c3a06d0a422788ff40d5b25304fb9bea3ecf6 . El acceso a la API y la importación de los datos históricos se implementan en sus respectivos issues.
