package com.barberiaroyal.barberia;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.http.HttpMethod;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.context.annotation.Bean;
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

                        // Permitir el acceso a los archivos del frontend.
                        .requestMatchers("/", "/index.html",
                                "/admin.html", "/barbero.html",
                                "/css/**", "/img/**", "/js/**",
                                "/error").permitAll()

                        // Permitir únicamente al administrador.
                        .requestMatchers("/api/admin/citas",
                                "/api/admin/citas/totales",
                                "/api/admin/csrf").hasRole("ADMIN")

                        // Tarea 3: Solo el administrador puede cancelar.
                        .requestMatchers(HttpMethod.POST,
                                "/api/admin/citas/*/cancelacion")
                        .hasRole("ADMIN")

                        // Permitir únicamente a los barberos.
                        .requestMatchers("/api/barbero/citas")
                        .hasRole("BARBERO")

                        // Bloquear las demás peticiones.
                        .anyRequest().denyAll())

                // Configurar la protección CSRF.
                .csrf(csrf -> csrf.csrfTokenRepository(
                        CookieCsrfTokenRepository.withHttpOnlyFalse()))

                // Habilitar autenticación básica.
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    // Usuarios temporales para realizar las pruebas.
    @Bean
    UserDetailsService usuariosDePrueba() {

        // Usuario administrador.
        UserDetails admin = User.withUsername("admin")
                .password("{noop}prueba123")
                .roles("ADMIN")
                .build();

        // Usuario del barbero Andrés.
        UserDetails andres = User.withUsername("andres@example.com")
                .password("{noop}andres123")
                .roles("BARBERO")
                .build();

        // Usuario del barbero Miguel.
        UserDetails miguel = User.withUsername("miguel@example.com")
                .password("{noop}miguel123")
                .roles("BARBERO")
                .build();

        // Guardamos los tres usuarios en memoria.
        return new InMemoryUserDetailsManager(admin, andres, miguel);
    }
}