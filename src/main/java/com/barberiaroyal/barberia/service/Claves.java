package com.barberiaroyal.barberia.service;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Convierte la contraseña escrita en el hash BCrypt que se guarda en usuarios.contrasena. */
@Component
public class Claves {

    public static final String LONGITUD = "La contraseña debe tener entre 8 y 72 caracteres.";

    // BCrypt solo usa los primeros 72 bytes: una contraseña más larga se rechaza en lugar de recortarla.
    public static boolean cabeEnBcrypt(String clave) {
        return clave.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private final PasswordEncoder encoder;

    public Claves(PasswordEncoder encoder) {
        this.encoder = encoder;
    }

    public String cifrar(String clave) {
        if (clave == null || clave.length() < 8 || !cabeEnBcrypt(clave)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, LONGITUD);
        }
        return encoder.encode(clave);
    }
}
