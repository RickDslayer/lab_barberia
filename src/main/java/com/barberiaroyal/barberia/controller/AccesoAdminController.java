package com.barberiaroyal.barberia.controller;

import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

import com.barberiaroyal.barberia.service.AccesoAdminService;
import com.barberiaroyal.barberia.service.Claves;
import com.barberiaroyal.barberia.service.AccesoAdminService.Acceso;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// A-05: alta, enlace y cambio de contraseña de las cuentas de los barberos.
@Tag(name = "Admin · Accesos", description = "Cuentas de acceso de los barberos.")
@RestController
@RequestMapping("/api/admin")
public class AccesoAdminController {

    private static final String CORREO = "Escribe un correo válido de hasta 100 caracteres.";
    private static final String CLAVE = Claves.LONGITUD;

    public record AltaAcceso(@NotBlank(message = CORREO) @Email(message = CORREO) @Size(max = 100, message = CORREO)
                             String correo,
                             @NotBlank(message = CLAVE) @Size(min = 8, max = 72, message = CLAVE) String contrasena) {
        public AltaAcceso {
            // Los espacios alrededor del correo no cuentan; la validación se aplica al valor recortado.
            correo = correo == null ? null : correo.strip();
        }
    }

    public record NuevaClave(@NotBlank(message = CLAVE) @Size(min = 8, max = 72, message = CLAVE)
                             String contrasena) {}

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
}
