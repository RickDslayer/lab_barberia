package com.barberiaroyal.barberia.config;

import java.util.Locale;

import com.barberiaroyal.barberia.repository.PerfilRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static com.barberiaroyal.barberia.config.ConfiguracionLocal.autoridad;

// Separada de ConfiguracionLocal: las pruebas @WebMvcTest importan las reglas y el JWT
// sin necesidad de MySQL ni de los repositorios.
@Configuration
class ConfiguracionCuentas {

    /* =============================================================
       CUENTAS: comprobar correo y contraseña durante el login.
       ============================================================= */

    // BCrypt usa sal aleatoria: encode no devuelve el mismo texto en cada ejecución.
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Directorio de cuentas: las lee de MySQL (usuarios + perfiles) mediante JPA.
    // El nombre de usuario es el correo. Un perfil importado sin credenciales no puede entrar.
    @Bean
    UserDetailsService cuentas(PerfilRepository perfiles) {
        // buscarPorCorreo trae el usuario con join fetch: no hace falta una transacción abierta.
        return correo -> perfiles.buscarPorCorreo(correo.strip().toLowerCase(Locale.ROOT))
                .filter(perfil -> perfil.getUsuario().tieneCredenciales())
                .<UserDetails>map(perfil -> User.withUsername(perfil.getUsuario().getCorreo())
                        .password(perfil.getUsuario().getContrasena())
                        .authorities(autoridad(perfil.getRol()))
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Cuenta no encontrada"));
    }

    // DaoAuthenticationProvider busca la cuenta y comprueba la contraseña con BCrypt.
    // Si no coincide, lanza BadCredentialsException (también si el correo no existe).
    @Bean
    AuthenticationManager authenticationManager(UserDetailsService cuentas, PasswordEncoder encoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(cuentas);
        proveedor.setPasswordEncoder(encoder);
        return new ProviderManager(proveedor);
    }
}
