package com.barberiaroyal.barberia.config;

import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.Customizer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

@Configuration
class ConfiguracionLocal {

    // Configuración de la zona horaria.
    @Bean
    Clock relojDeAgenda() {
        return Clock.system(ZoneId.of("America/Bogota"));
    }

    // Configuración de los permisos de acceso.
    // Configuración de los permisos de acceso.
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {

        return http.authorizeHttpRequests(reglas -> reglas

                        // Permitir el procesamiento de errores.
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        // Permitir el acceso a los archivos del frontend.
                        .requestMatchers("/", "/index.html",
                                "/admin.html", "/barbero.html",
                                "/css/**", "/img/**", "/js/**",
                                "/error").permitAll()

                        // Permitir únicamente al administrador.
                        .requestMatchers("/api/admin/citas",
                                "/api/admin/citas/**",
                                "/api/admin/servicios",
                                "/api/admin/servicios/**")
                        .hasRole("ADMIN")

                        // Permitir únicamente a los barberos.
                        .requestMatchers("/api/barbero/citas")
                        .hasRole("BARBERO")

                        // Bloquear las demás peticiones.
                        .anyRequest().denyAll())

                // Habilitar autenticación básica.
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    // Usuarios temporales para realizar las pruebas.
    @Bean
    @Profile("local | test")
    UserDetailsService usuariosDePrueba(
            @Value("${LOCAL_ADMIN_PASSWORD:}") String adminPassword,
            @Value("${LOCAL_ANDRES_PASSWORD:}") String andresPassword,
            @Value("${LOCAL_MIGUEL_PASSWORD:}") String miguelPassword) {
        var encoder = new BCryptPasswordEncoder();
        // Sin una clave configurada, cada cuenta recibe una clave aleatoria no publicada.
        java.util.function.Function<String,String> hash = p -> "{bcrypt}" + encoder.encode(
                p.isBlank() ? java.util.UUID.randomUUID().toString() : p);

        // Usuario administrador.
        UserDetails admin = User.withUsername("admin")
                .password(hash.apply(adminPassword))
                .roles("ADMIN")
                .build();

        // Usuario del barbero Andrés.
        UserDetails andres = User.withUsername("andres@example.com")
                .password(hash.apply(andresPassword))
                .roles("BARBERO")
                .build();

        // Usuario del barbero Miguel.
        UserDetails miguel = User.withUsername("miguel@example.com")
                .password(hash.apply(miguelPassword))
                .roles("BARBERO")
                .build();

        // Guardamos los tres usuarios en memoria.
        return new InMemoryUserDetailsManager(admin, andres, miguel);
    }
}