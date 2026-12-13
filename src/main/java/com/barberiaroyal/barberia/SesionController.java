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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sesion")
class SesionController {
    private final JdbcTemplate jdbc;

    SesionController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
        var cuentas = jdbc.query("""
                SELECT u.id, u.correo, u.contrasena, p.rol, p.barbero_id,
                       CASE WHEN p.rol = 'barbero' THEN b.nombre ELSE p.nombre END AS nombre
                FROM usuarios u JOIN perfiles p ON p.id = u.id
                LEFT JOIN barberos b ON b.id = p.barbero_id
                WHERE u.correo = ?
                """, (fila, numero) -> new Cuenta(
                new Perfil(fila.getLong("id"), fila.getString("rol"),
                        fila.getObject("barbero_id", Long.class), fila.getString("nombre"),
                        fila.getString("correo")),
                fila.getString("contrasena")), datos.correo().strip().toLowerCase(Locale.ROOT));

        Cuenta cuenta = cuentas.isEmpty() ? null : cuentas.getFirst();
        if (cuenta == null || !datos.contrasena().equals(cuenta.contrasena())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        Perfil perfil = cuenta.perfil();
        if (!perfil.rol().equals(datos.panel()) ||
                ("barbero".equals(perfil.rol()) && perfil.barberoId() == null)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        jdbc.update("UPDATE usuarios SET ultimo_ingreso = UTC_TIMESTAMP() WHERE id = ?", perfil.usuarioId());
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

    private record Cuenta(Perfil perfil, String contrasena) {}
}
