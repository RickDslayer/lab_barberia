package com.barberiaroyal.barberia.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.barberiaroyal.barberia.entity.Barberos;
import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.entity.Usuarios;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.PerfilRepository;
import com.barberiaroyal.barberia.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * A-05: cuentas de acceso de los barberos (usuarios + perfiles) en MySQL local.
 * Las contraseñas se guardan como hash BCrypt (Claves.cifrar), el mismo que comprueba el login.
 */
@Service
public class AccesoAdminService {

    /** sin_cuenta: no hay perfil; pendiente: perfil importado sin credenciales;
     *  sin_ingreso: credenciales sin primer ingreso; activa: ya ingresó alguna vez.
     *  ultimoIngreso va en UTC sin zona; el panel le añade la Z. */
    public record Acceso(long barberoId, String barbero, boolean activo, String correo,
                         LocalDateTime ultimoIngreso, String estado) {}

    private final BarberoRepository barberos;
    private final PerfilRepository perfiles;
    private final UsuarioRepository usuarios;
    private final Claves claves;

    public AccesoAdminService(BarberoRepository barberos, PerfilRepository perfiles, UsuarioRepository usuarios,
                              Claves claves) {
        this.claves = claves;
        this.barberos = barberos;
        this.perfiles = perfiles;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<Acceso> listar() {
        Map<Long, Usuarios> cuentas = new HashMap<>();
        for (Perfiles perfil : perfiles.conBarbero()) cuentas.put(perfil.getBarbero().getId(), perfil.getUsuario());
        return barberos.findAllByOrderByNombreAscIdAsc().stream()
                .map(barbero -> acceso(barbero, cuentas.get(barbero.getId()))).toList();
    }

    private static Acceso acceso(Barberos barbero, Usuarios cuenta) {
        LocalDateTime ingreso = cuenta == null || cuenta.getUltimoIngreso() == null ? null
                : LocalDateTime.ofInstant(cuenta.getUltimoIngreso(), ZoneOffset.UTC);
        String estado = cuenta == null ? "sin_cuenta"
                : !cuenta.tieneCredenciales() ? "pendiente"
                : ingreso == null ? "sin_ingreso" : "activa";
        return new Acceso(barbero.getId(), barbero.getNombre(), barbero.isActivo(),
                cuenta == null ? null : cuenta.getCorreo(), ingreso, estado);
    }

    /**
     * Crea la cuenta del barbero o completa la de un perfil importado sin credenciales.
     * Bloquea la fila del barbero para que dos altas simultáneas se atiendan una tras otra.
     */
    @Transactional
    public Acceso crearOEnlazar(long barberoId, String correo, String clave) {
        String correoNormalizado = correo.strip().toLowerCase(Locale.ROOT);
        String hash = claves.cifrar(clave);

        Barberos barbero = barberos.bloquear(barberoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no existe."));
        var perfil = perfiles.bloquearPorBarbero(barberoId);
        if (perfil.isPresent() && perfil.get().getUsuario().tieneCredenciales()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El barbero ya tiene una cuenta de acceso.");
        }
        Long propia = perfil.map(Perfiles::getId).orElse(null);
        boolean ocupado = propia == null ? usuarios.existsByCorreo(correoNormalizado)
                : usuarios.existsByCorreoAndIdNot(correoNormalizado, propia);
        if (ocupado) throw correoOcupado(null);

        try {
            if (perfil.isEmpty()) {
                Usuarios cuenta = usuarios.saveAndFlush(new Usuarios(correoNormalizado, hash));
                perfiles.saveAndFlush(Perfiles.barbero(cuenta, barbero));
            } else {
                // Perfil existente (por ejemplo, importado) sin credenciales: se completa.
                Usuarios cuenta = perfil.get().getUsuario();
                cuenta.asignarCredenciales(correoNormalizado, hash);
                usuarios.flush();
            }
        } catch (DataIntegrityViolationException e) {
            // Alta simultánea con el mismo correo en otro barbero: lo detectan los índices únicos
            // (usuarios.correo y perfiles.barbero_id). La transacción se revierte completa.
            throw correoOcupado(e);
        }

        return listar().stream().filter(a -> a.barberoId() == barberoId).findFirst().orElseThrow();
    }

    private static ResponseStatusException correoOcupado(Throwable causa) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está asignado a otra cuenta.", causa);
    }

    /** Cambia solo usuarios.contrasena de la cuenta enlazada al barbero. */
    @Transactional
    public void cambiarClave(long barberoId, String clave) {
        if (usuarios.cambiarClaveDeBarbero(barberoId, claves.cifrar(clave)) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no tiene una cuenta de acceso.");
        }
    }
}
