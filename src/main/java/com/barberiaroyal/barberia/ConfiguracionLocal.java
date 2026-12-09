package com.barberiaroyal.barberia;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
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
                        "/css/**", "/img/**", "/js/**", "/error", "/api/sesion", "/api/sesion/csrf").permitAll()
                .anyRequest().denyAll())
                .logout(logout -> logout.logoutUrl("/api/sesion/salir")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .build();
    }
}
