# Barbería Royal — base frontend para Spring Boot

Java 21 · Spring Boot 3.5.16 · Maven Wrapper.

El proyecto conserva las tres interfaces originales, estilos e imagen. El JavaScript sólo controla la presentación (menús, iconos, animación, calendario visual, pestañas, modales y campos). No hay autenticación, API, datos simulados, almacenamiento, validación ni reglas de negocio en el navegador. Los botones de envío están deshabilitados y los formularios no se envían. Las vistas de panel se abren mediante un control explícito de vista previa, no mediante un inicio de sesión simulado. No se deben ingresar credenciales reales.

## Ejecutar
Abrir `pom.xml` como proyecto Maven en IntelliJ con JDK 21. En la configuración de ejecución, definir `SPRING_DATASOURCE_PASSWORD` con la contraseña local. Para preparar MySQL 8.4 con Docker Compose, usar esa misma variable en la terminal. Por ejemplo, en Bash:

```bash
read -rs -p "Contraseña local de MySQL: " SPRING_DATASOURCE_PASSWORD
export SPRING_DATASOURCE_PASSWORD
docker compose up -d --wait
```

Cuando MySQL acepte conexiones, ejecutar `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`) o iniciar `BarberiaApplication` desde IntelliJ. El perfil predeterminado es `local`. Compose crea la base `barberia`, el usuario `barberia` y un volumen persistente por proyecto. Las credenciales de inicialización se aplican al crear el volumen. Si se usa un servidor MySQL 8.4 existente, crear una base con `utf8mb4`, dar al usuario permisos sobre esa base para las migraciones y definir `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. Para cambiar el puerto de Compose y el del perfil local, definir `MYSQL_PORT`.

Flyway aplica las migraciones de `src/main/resources/db/migration` al arrancar. La versión 1 crea la tabla de servicios vacía. Las migraciones siguientes amplían el esquema y la importación en #2 deberá verificar que los importes del origen caben exactamente en la precisión elegida. Un error de conexión apunta al servidor o puerto, «Access denied» indica un problema de acceso y un error de validación o ejecución de Flyway identifica la migración afectada. El historial queda en `flyway_schema_history`.

Ejecutar `./mvnw test` con Docker disponible. Testcontainers inicia MySQL 8.4 en un puerto independiente, aplica las migraciones e inserta un servicio sintético para verificarlo mediante JDBC.

Para cargar el mismo servicio sintético en dos bases de desarrollo, ejecutar en cada equipo después del primer arranque:

```bash
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < src/test/resources/datos/servicio_prueba.sql
```

- http://localhost:8080/
- http://localhost:8080/admin.html
- http://localhost:8080/barbero.html

El backend se implementará por los responsables de los issues. En cada integración se deben quitar los bloqueos de envío correspondientes, conectar las rutas /api del mismo origen, mostrar datos y errores devueltos por el servidor y retirar los controles de vista previa.

Las plantillas HTML (template) conservan la estructura de tarjetas y filas dinámicas sin inventar registros. Los contenedores e IDs originales se conservan para la integración. Los valores de disponibilidad, total, duración, permisos, vacaciones y estados deben proceder de Spring Boot.

Node, datos JSON y SQL de Supabase ya no forman parte de esta base activa. Las referencias históricas se conservan en Git: https://github.com/RickDslayer/lab_barberia/tree/0f0c3a06d0a422788ff40d5b25304fb9bea3ecf6 . El acceso a la API y la importación de los datos históricos se implementan en sus respectivos issues.
