package com.barberiaroyal.barberia.config;

import java.time.Clock;
import java.time.ZoneId;

import com.barberiaroyal.barberia.exception.ErroresApi;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class ConfiguracionLocal {

    // Configuración de la zona horaria.
    @Bean
    Clock relojDeAgenda() {
        return Clock.system(ZoneId.of("America/Bogota"));
    }

    // Configuración de los permisos de acceso. La sesión se abre con POST /api/sesion
    // contra las cuentas locales de MySQL.
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(reglas -> reglas

                        // Permitir el procesamiento de errores.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // Permitir el acceso a los archivos del frontend y a la API pública.
                        .requestMatchers("/", "/index.html", "/admin.html", "/barbero.html",
                                "/css/**", "/img/**", "/js/**", "/error", "/api/publico/**").permitAll()

                        // Inicio, consulta y cierre de sesión.
                        .requestMatchers(HttpMethod.POST, "/api/sesion").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/sesion/csrf").permitAll()
                        .requestMatchers("/api/sesion").authenticated()

                        // Paneles por rol.
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/barbero/**").hasRole("BARBERO")

                        // Bloquear las demás peticiones.
                        .anyRequest().denyAll())
                // A-06: 401 y 403 con el mismo formato JSON que el resto de la API.
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint((peticion, respuesta, e) -> ErroresApi.escribir(
                                respuesta, 401, "Inicia sesión para continuar."))
                        .accessDeniedHandler((peticion, respuesta, e) -> ErroresApi.escribir(
                                respuesta, 403, "No tienes permiso para esta operación.")))
                .build();
    }
}
