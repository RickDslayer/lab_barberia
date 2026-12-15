package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.repository.PerfilRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Clock;
import java.util.Locale;

@Service
public class SesionService {
    private final AuthenticationManager autenticacion;
    private final PerfilRepository perfiles;
    private final Clock reloj;

    public SesionService(AuthenticationManager autenticacion, PerfilRepository perfiles, Clock reloj) {
        this.autenticacion = autenticacion;
        this.perfiles = perfiles;
        this.reloj = reloj;
    }

    // 401 si el correo o la contraseña no coinciden; 403 si la cuenta no es del panel elegido
    // o es un barbero sin ficha enlazada. Solo un ingreso válido actualiza ultimo_ingreso.
    @Transactional
    public Perfiles iniciar(String correo, String contrasena, String panel) {
        String normalizado = correo.strip().toLowerCase(Locale.ROOT);
        // Ninguna contraseña guardada supera los 72 bytes de BCrypt.
        if (!Claves.cabeEnBcrypt(contrasena)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        try {
            // DaoAuthenticationProvider busca la cuenta y compara la contraseña con el hash BCrypt.
            // Si falla, lanza una AuthenticationException y no se emite ningún token.
            autenticacion.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(normalizado, contrasena));
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        Perfiles perfil = perfiles.buscarPorCorreo(normalizado)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!perfil.getRol().equals(panel) || (perfil.esBarbero() && perfil.getBarbero() == null)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        perfil.getUsuario().registrarIngreso(reloj.instant());
        // flush: el ingreso queda escrito ya, también para consultas JDBC de la misma transacción.
        perfiles.flush();
        return perfil;
    }
}
