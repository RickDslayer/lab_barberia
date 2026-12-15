package com.barberiaroyal.barberia;

import java.util.Locale;
import java.util.UUID;
import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.entity.Usuarios;
import com.barberiaroyal.barberia.repository.PerfilRepository;
import com.barberiaroyal.barberia.repository.UsuarioRepository;
import com.barberiaroyal.barberia.service.Claves;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("alta-local")
class AltaLocal implements ApplicationRunner {
    private final Environment entorno;
    private final UsuarioRepository usuarios;
    private final PerfilRepository perfiles;
    private final Claves claves;

    AltaLocal(Environment entorno, UsuarioRepository usuarios, PerfilRepository perfiles, Claves claves) {
        this.claves = claves;
        this.entorno = entorno;
        this.usuarios = usuarios;
        this.perfiles = perfiles;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        String correo = entorno.getRequiredProperty("BARBERIA_ALTA_CORREO").strip().toLowerCase(Locale.ROOT);
        String clave = entorno.getRequiredProperty("BARBERIA_ALTA_CLAVE");
        if (!correo.matches("[^\\s@]+@[^\\s@]+") || correo.length() > 100 ||
                clave.isBlank() || clave.length() < 8 || !Claves.cabeEnBcrypt(clave)) {
            throw new IllegalArgumentException("Revisa el correo y la longitud de la contraseña de alta (8 a 72 caracteres)");
        }
        // Se guarda el hash BCrypt, el mismo formato que comprueba el inicio de sesión.
        String hash = claves.cifrar(clave);

        String origen = entorno.getProperty("BARBERIA_ALTA_UUID");
        if (origen != null) {
            Usuarios cuenta = perfiles.bloquearPorUuidOrigen(UUID.fromString(origen).toString())
                    .map(Perfiles::getUsuario)
                    .filter(Usuarios::sinCredenciales)
                    .orElseThrow(() -> new IllegalArgumentException("El perfil importado no existe o ya tiene credenciales"));
            cuenta.asignarCredenciales(correo, hash);
            usuarios.flush();
            return;
        }

        String nombre = entorno.getRequiredProperty("BARBERIA_ALTA_NOMBRE").strip();
        if (nombre.isEmpty() || nombre.length() > 80) {
            throw new IllegalArgumentException("El nombre debe tener entre 1 y 80 caracteres");
        }
        Usuarios cuenta = usuarios.saveAndFlush(new Usuarios(correo, hash));
        perfiles.saveAndFlush(Perfiles.admin(cuenta, nombre));
    }
}
