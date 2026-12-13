package com.barberiaroyal.barberia.controller;
import com.barberiaroyal.barberia.dto.servicio.ServicioActivoRequest;
import com.barberiaroyal.barberia.dto.servicio.ServicioDTO;
import com.barberiaroyal.barberia.dto.servicio.ServicioResponse;
import com.barberiaroyal.barberia.service.ServicioService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/admin/servicios")
public class ServicioController {
    private final ServicioService service;
    public ServicioController(ServicioService service) { this.service = service; }

    @GetMapping
    public List<ServicioResponse> listar() { return service.listar(); }

    // Token de la sesión actual; solo accesible al administrador.
    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) { return token; }

    @PostMapping
    public ResponseEntity<ServicioResponse> crear(@Valid @RequestBody ServicioDTO dto) {
        ServicioResponse s = service.crear(dto);
        return ResponseEntity.created(URI.create("/api/admin/servicios/" + s.id())).body(s);
    }
    @PutMapping("/{id}")
    public ServicioResponse editar(@PathVariable Long id, @Valid @RequestBody ServicioDTO dto) {
        return service.editar(id, dto);
    }
    @PatchMapping("/{id}/activo")
    public ServicioResponse cambiarActivo(@PathVariable Long id, @Valid @RequestBody ServicioActivoRequest dto) {
        return service.cambiarActivo(id, dto);
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        service.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
