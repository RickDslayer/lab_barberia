package com.barberiaroyal.barberia.controller;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.barberiaroyal.barberia.service.AccesoAdminService;
import com.barberiaroyal.barberia.service.AccesoAdminService.Acceso;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

// A-05: alta, enlace y cambio de contraseña de las cuentas de los barberos.
@RestController
@RequestMapping("/api/admin")
public class AccesoAdminController {

    public record AltaAcceso(@NotBlank @Email @Size(max = 100) String correo,
                             @NotBlank @Size(min = 8, max = 128) String contrasena) {
        public AltaAcceso {
            // Los espacios alrededor del correo no cuentan; la validación se aplica al valor recortado.
            correo = correo == null ? null : correo.strip();
        }
    }

    public record NuevaClave(@NotBlank @Size(min = 8, max = 128) String contrasena) {}

    private final AccesoAdminService accesos;

    public AccesoAdminController(AccesoAdminService accesos) {
        this.accesos = accesos;
    }

    @GetMapping("/accesos")
    public List<Acceso> listar() {
        return accesos.listar();
    }

    @PostMapping("/barberos/{id}/acceso")
    @ResponseStatus(HttpStatus.CREATED)
    public Acceso crear(@PathVariable long id, @Valid @RequestBody AltaAcceso datos) {
        return accesos.crearOEnlazar(id, datos.correo(), datos.contrasena());
    }

    @PutMapping("/barberos/{id}/acceso/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarClave(@PathVariable long id, @Valid @RequestBody NuevaClave datos) {
        accesos.cambiarClave(id, datos.contrasena());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalido(MethodArgumentNotValidException e) {
        Map<String, String> errores = new TreeMap<>();
        e.getBindingResult().getFieldErrors().forEach(error -> errores.putIfAbsent(error.getField(),
                "correo".equals(error.getField()) ? "Escribe un correo válido de hasta 100 caracteres."
                        : "La contraseña debe tener entre 8 y 128 caracteres."));
        return ResponseEntity.badRequest().body(Map.of("mensaje", "Revisa los datos del acceso.", "errores", errores));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> ilegible() {
        return ResponseEntity.badRequest().body(Map.of("mensaje", "La solicitud no es válida.", "errores", Map.of()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, Object>> estado(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
                .body(Map.of("mensaje", e.getReason() == null ? "" : e.getReason(), "errores", Map.of()));
    }
}
