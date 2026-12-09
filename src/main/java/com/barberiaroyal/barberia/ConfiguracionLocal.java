package com.barberiaroyal.barberia;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class ConfiguracionLocal {
    @Bean
    Clock relojDeAgenda() {
        return Clock.system(ZoneId.of("America/Bogota"));
    }

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(reglas -> reglas
                .requestMatchers("/", "/index.html", "/admin.html", "/barbero.html",
                        "/css/**", "/img/**", "/js/**", "/error", "/api/publico/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/sesion").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/sesion/csrf").permitAll()
                .requestMatchers("/api/sesion").authenticated()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/barbero/**").hasRole("BARBERO")
                .anyRequest().denyAll())
                .exceptionHandling(errores -> errores.authenticationEntryPoint(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }
}
