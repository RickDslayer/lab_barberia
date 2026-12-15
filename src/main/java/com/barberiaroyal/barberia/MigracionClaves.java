package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.repository.UsuarioRepository;
import com.barberiaroyal.barberia.service.Claves;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Al arrancar, cifra con BCrypt las contraseñas que una base anterior guardó en texto plano,
 * de modo que esas cuentas siguen entrando con la misma contraseña. Si ya están todas cifradas,
 * no hace nada. Una contraseña de más de 72 bytes no cabe en BCrypt: se avisa en el registro y
 * hay que asignar una nueva (panel de accesos o perfil alta-local).
 */
@Component
class MigracionClaves implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(MigracionClaves.class);

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    MigracionClaves(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        int cifradas = 0;
        for (var cuenta : usuarios.clavesSinCifrar()) {
            if (!Claves.cabeEnBcrypt(cuenta.getContrasena())) {
                log.warn("La cuenta {} tiene una contraseña de más de 72 bytes: asígnale una nueva.", cuenta.getId());
                continue;
            }
            cifradas += usuarios.cifrarClave(cuenta.getId(), cuenta.getContrasena(),
                    encoder.encode(cuenta.getContrasena()));
        }
        if (cifradas > 0) log.info("Se cifraron con BCrypt {} contraseñas guardadas en texto plano.", cifradas);
    }
}
