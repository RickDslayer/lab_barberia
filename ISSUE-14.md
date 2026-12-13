# Issue #14 — Gestión administrativa de barberos

CRUD en /api/admin/barberos. El PUT permite desactivar sin borrar historial.
La respuesta incluye las jornadas ordenadas. El frontend conserva el ID devuelto por POST.
La edición y persistencia de jornadas se reserva al #15; todavía no se verifica el reintento de ese guardado.

## Base de datos
Las instalaciones nuevas usan database/01_schema.sql con RESTRICT en perfiles, horarios y vacaciones.
En instalaciones existentes las claves foráneas antiguas deben actualizarse de forma no destructiva antes de certificar la protección a nivel SQL. No se añade un script de corrección al repositorio.
Los scripts históricos 04–07 se conservan.

## Verificación pendiente
Compilación Maven, pruebas de integración MySQL, seguridad HTTP, regresiones frontend, concurrencia y coordinación con #15. No se considera completado hasta verificar los criterios del issue.
