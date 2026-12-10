package com.barberiaroyal.barberia.config;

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
                        "/css/**", "/img/**", "/js/**", "/error").permitAll()
                .anyRequest().denyAll())
                .build();
    }
}
