package com.barberiaroyal.barberia.exception;

import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.lang.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * A-06: errores REST coherentes para toda la API: {status, codigo, mensaje, errores}.
 * Los manejadores propios de un controlador (por ejemplo, el de servicios) tienen prioridad.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class ErroresApi extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ErroresApi.class);

    public static Map<String, Object> cuerpo(int status, String mensaje, Map<String, String> errores) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        HttpStatus estado = HttpStatus.resolve(status);
        cuerpo.put("status", status);
        cuerpo.put("codigo", estado == null ? "ERROR" : estado.name());
        cuerpo.put("mensaje", mensaje);
        cuerpo.put("errores", errores);
        return cuerpo;
    }

    /** Escribe el mismo formato fuera de Spring MVC (filtros de seguridad). */
    public static void escribir(HttpServletResponse respuesta, int status, String mensaje) throws IOException {
        respuesta.setStatus(status);
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding("UTF-8");
        String texto = mensaje.replace("\\", "\\\\").replace("\"", "\\\"");
        respuesta.getWriter().write("{\"status\":" + status + ",\"codigo\":\"" + HttpStatus.valueOf(status).name()
                + "\",\"mensaje\":\"" + texto + "\",\"errores\":{}}");
    }

    private static ResponseEntity<Object> responder(int status, String mensaje, Map<String, String> errores) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo(status, mensaje, errores));
    }

    private static String mensajePorDefecto(int status) {
        return switch (status) {
            case 400 -> "La solicitud no es válida.";
            case 401 -> "Inicia sesión para continuar.";
            case 403 -> "No tienes permiso para esta operación.";
            case 404 -> "El recurso no existe.";
            case 405 -> "Método no permitido.";
            case 409 -> "La operación entra en conflicto con el estado actual.";
            case 415 -> "Tipo de contenido no admitido.";
            default -> status >= 500 ? "Error interno del servidor." : "No se pudo completar la solicitud.";
        };
    }

    @ExceptionHandler(TurnoOcupadoException.class)
    public ResponseEntity<Object> ocupado(TurnoOcupadoException error) {
        var datos = cuerpo(409, error.getMessage(), Map.of());
        datos.put("codigo", "TURNO_OCUPADO");
        return ResponseEntity.status(409).body(datos);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Object> estado(ResponseStatusException e) {
        int status = e.getStatusCode().value();
        return responder(status, e.getReason() == null ? mensajePorDefecto(status) : e.getReason(), Map.of());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> tipo(MethodArgumentTypeMismatchException e) {
        return responder(400, "Parámetro inválido.", Map.of(e.getName(), "Tipo de dato incorrecto."));
    }

    // Los triggers y procedimientos de 01_schema.sql informan reglas de negocio con SIGNAL SQLSTATE '45000'.
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Object> datos(DataAccessException e) {
        for (Throwable causa = e; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && "45000".equals(sql.getSQLState())) {
                return responder(409, sql.getMessage(), Map.of());
            }
        }
        if (e instanceof org.springframework.dao.PessimisticLockingFailureException) {
            return responder(409, "La operación coincide con otra actualización. Intenta nuevamente.", Map.of());
        }
        if (e instanceof DataIntegrityViolationException) {
            return responder(409, "Los datos entran en conflicto con un registro existente.", Map.of());
        }
        LOG.error("Error de acceso a datos", e);
        return responder(500, mensajePorDefecto(500), Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> inesperado(Exception e) throws Exception {
        // Los rechazos de seguridad los responde Spring Security con 401/403.
        if (e instanceof AccessDeniedException || e instanceof AuthenticationException) {
            throw e;
        }
        LOG.error("Error no controlado", e);
        return responder(500, mensajePorDefecto(500), Map.of());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders cabeceras, HttpStatusCode status, WebRequest peticion) {
        Map<String, String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(error -> errores.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return responder(400, "Revisa los datos enviados.", errores);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException e,
            HttpHeaders cabeceras, HttpStatusCode status, WebRequest peticion) {
        return responder(400, "Revisa los datos enviados.", Map.of());
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
            HttpHeaders cabeceras, HttpStatusCode status, WebRequest peticion) {
        return responder(400, "El cuerpo de la solicitud no es un JSON válido.", Map.of());
    }

    // Resto de excepciones estándar de Spring MVC (método no permitido, parámetro ausente, 404...).
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, @Nullable Object cuerpo,
            HttpHeaders cabeceras, HttpStatusCode status, WebRequest peticion) {
        // Conserva cabeceras como Allow (405).
        return ResponseEntity.status(status).headers(cabeceras).contentType(MediaType.APPLICATION_JSON)
                .body(cuerpo(status.value(), mensajePorDefecto(status.value()), Map.of()));
    }
}
