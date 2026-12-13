package com.barberiaroyal.barberia.exception;
import com.barberiaroyal.barberia.controller.ServicioController;
import com.fasterxml.jackson.databind.JsonMappingException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.LinkedHashMap;
import java.util.Map;

// Tiene prioridad sobre el manejador global ErroresApi para el controlador de servicios.
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = ServicioController.class)
public class ServicioExceptionHandler {
    private ResponseEntity<Map<String,Object>> respuesta(int status, String mensaje, Map<String,String> errores) {
        return ResponseEntity.status(status).body(ErroresApi.cuerpo(status, mensaje, errores));
    }
    @ExceptionHandler(ServicioNotFoundException.class)
    public ResponseEntity<Map<String,Object>> noEncontrado(ServicioNotFoundException e) {
        return respuesta(404, e.getMessage(), Map.of("id", e.getMessage()));
    }
    @ExceptionHandler(ServicioConflictException.class)
    public ResponseEntity<Map<String,Object>> conflicto(ServicioConflictException e) {
        return respuesta(409, e.getMessage(), Map.of(e.getCampo(), e.getMessage()));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String,Object>> validacion(MethodArgumentNotValidException e) {
        Map<String,String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> errores.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return respuesta(400, "Datos inválidos", errores);
    }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String,Object>> json(HttpMessageNotReadableException e) {
        String campo = "json";
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JsonMappingException m && !m.getPath().isEmpty()) {
                String f = m.getPath().getFirst().getFieldName();
                if (f != null) campo = f;
                break;
            }
        }
        return respuesta(400, "JSON inválido", Map.of(campo, "Tipo de dato incorrecto o JSON inválido"));
    }
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String,Object>> tipo(MethodArgumentTypeMismatchException e) {
        return respuesta(400, "Parámetro inválido", Map.of(e.getName(), "Tipo de dato incorrecto"));
    }
}
