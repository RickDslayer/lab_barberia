package com.barberiaroyal.barberia;

import java.util.List;
import java.util.Locale;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.service.SesionService;

@RestController
@RequestMapping("/api/sesion")
class SesionController {
    private final SesionService sesiones;

    SesionController(SesionService sesiones) {
        this.sesiones = sesiones;
    }

    @GetMapping("/csrf")
    CsrfToken csrf(CsrfToken token, HttpServletResponse respuesta) {
        respuesta.setHeader("Cache-Control", "no-store");
        return token;
    }

    @GetMapping
    Perfil actual(@AuthenticationPrincipal Perfil perfil, HttpServletResponse respuesta) {
        respuesta.setHeader("Cache-Control", "no-store");
        return perfil;
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cerrar(HttpServletRequest peticion, HttpServletResponse respuesta, Authentication autenticacion) {
        new SecurityContextLogoutHandler().logout(peticion, respuesta, autenticacion);
        respuesta.setHeader("Cache-Control", "no-store");
    }

    @PostMapping
    Perfil iniciar(@Valid @RequestBody Login datos, HttpServletRequest peticion, HttpServletResponse respuesta) {
        Perfiles cuenta = sesiones.iniciar(datos.correo(), datos.contrasena(), datos.panel());
        Perfil perfil = new Perfil(cuenta.getId(), cuenta.getRol(),
                cuenta.getBarbero() == null ? null : cuenta.getBarbero().getId(),
                cuenta.nombreVisible(), cuenta.getUsuario().getCorreo());

        if (peticion.getSession(false) != null) {
            peticion.getSession(false).invalidate();
        }
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                perfil, null, List.of(new SimpleGrantedAuthority("ROLE_" + perfil.rol().toUpperCase(Locale.ROOT)))));
        SecurityContextHolder.setContext(contexto);
        new HttpSessionSecurityContextRepository().saveContext(contexto, peticion, respuesta);
        respuesta.setHeader("Cache-Control", "no-store");
        return perfil;
    }

    record Login(@NotBlank @Email @Size(max = 100) String correo,
                 @NotBlank @Size(max = 128) String contrasena,
                 @NotBlank @Pattern(regexp = "admin|barbero") String panel) {}

    // getName() devuelve el correo: los módulos de agenda identifican al barbero con Principal.getName().
    record Perfil(long usuarioId, String rol, Long barberoId, String nombre, String correo)
            implements java.security.Principal, java.io.Serializable {
        @Override
        @com.fasterxml.jackson.annotation.JsonIgnore
        public String getName() {
            return correo;
        }
    }

}
