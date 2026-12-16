package com.barberiaroyal.barberia;

import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.service.JwtService;
import com.barberiaroyal.barberia.service.SesionService;

/**
 * Sesión con JWT. POST comprueba correo y contraseña y devuelve el token Bearer;
 * GET devuelve el perfil del token recibido. No hay sesión en el servidor: para cerrar
 * la sesión, el navegador descarta el token (que caduca solo al cumplir su vigencia).
 */
@Tag(name = "Sesión", description = "Inicio de sesión (emite el JWT) y perfil del token.")
@RestController
@RequestMapping("/api/sesion")
class SesionController {
    private final SesionService sesiones;
    private final JwtService tokens;

    SesionController(SesionService sesiones, JwtService tokens) {
        this.sesiones = sesiones;
        this.tokens = tokens;
    }

    @PostMapping
    Sesion iniciar(@Valid @RequestBody Login datos, HttpServletResponse respuesta) {
        Perfiles cuenta = sesiones.iniciar(datos.correo(), datos.contrasena(), datos.panel());
        JwtService.Token token = tokens.emitir(cuenta);
        respuesta.setHeader("Cache-Control", "no-store");
        return new Sesion(token.accessToken(), token.tokenType(), token.expiresIn(), new Perfil(
                cuenta.getId(), cuenta.getRol(),
                cuenta.getBarbero() == null ? null : cuenta.getBarbero().getId(),
                cuenta.nombreVisible(), cuenta.getUsuario().getCorreo()));
    }

    // El filtro de Resource Server ya validó firma, emisor y vigencia antes de llegar aquí.
    @GetMapping
    Perfil actual(@AuthenticationPrincipal Jwt jwt, HttpServletResponse respuesta) {
        respuesta.setHeader("Cache-Control", "no-store");
        Number barbero = jwt.getClaim("barberoId");
        return new Perfil(((Number) jwt.getClaim("usuarioId")).longValue(), jwt.getClaimAsString("rol"),
                barbero == null ? null : barbero.longValue(), jwt.getClaimAsString("nombre"), jwt.getSubject());
    }

    record Login(@NotBlank @Email @Size(max = 100) String correo,
                 @NotBlank @Size(max = 128) String contrasena,
                 @NotBlank @Pattern(regexp = "admin|barbero") String panel) {}

    record Sesion(String accessToken, String tokenType, long expiresIn, Perfil perfil) {}

    record Perfil(long usuarioId, String rol, Long barberoId, String nombre, String correo) {}
}
