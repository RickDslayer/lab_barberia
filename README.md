# Barbería Royal — base frontend para Spring Boot

Java 21 · Spring Boot 3.5.16 · Maven Wrapper.

Esta rama conserva las tres interfaces originales, estilos e imagen. El JavaScript sólo controla la presentación (menús, iconos, animación, calendario visual, pestañas, modales y campos). No hay autenticación, API, datos simulados, almacenamiento, validación ni reglas de negocio en el navegador. Los botones de envío están deshabilitados y los formularios no se envían. Las vistas de panel se abren mediante un control explícito de vista previa, no mediante un inicio de sesión simulado. No se deben ingresar credenciales reales.

## Ejecutar
Abrir pom.xml como proyecto Maven en IntelliJ con JDK 21 o usar `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`).

- http://localhost:8080/
- http://localhost:8080/admin.html
- http://localhost:8080/barbero.html

El backend se implementará por los responsables de los issues. En cada integración se deben quitar los bloqueos de envío correspondientes, conectar las rutas /api del mismo origen, mostrar datos y errores devueltos por el servidor y retirar los controles de vista previa.

Las plantillas HTML (template) conservan la estructura de tarjetas y filas dinámicas sin inventar registros. Los contenedores e IDs originales se conservan para la integración. Los valores de disponibilidad, total, duración, permisos, vacaciones y estados deben proceder de Spring Boot.

Node, datos JSON y SQL de Supabase ya no forman parte de esta base activa. Las referencias históricas se conservan en Git: https://github.com/RickDslayer/lab_barberia/tree/0f0c3a06d0a422788ff40d5b25304fb9bea3ecf6 . La migración MySQL, Security, JPA y Flyway se realizan por separado según la guía (#1–6). No se modifica el POM acordado en main.
