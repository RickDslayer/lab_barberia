package com.barberiaroyal.barberia.config;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.barberiaroyal.barberia.exception.ErroresApi;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

@Configuration
public class ConfiguracionLocal {

    // Configuración de la zona horaria.
    @Bean
    Clock relojDeAgenda() {
        return Clock.system(ZoneId.of("America/Bogota"));
    }

    /* =============================================================
       1. JWT: firmar el token al emitirlo y verificarlo al recibirlo.
       ============================================================= */

    // El texto se usa tal cual en UTF-8 (sin Base64 ni trim) como clave HS256.
    @Bean
    public SecretKey claveJwt(@Value("${barberia.jwt.secret}") String secreto) {
        byte[] bytes = secreto.getBytes(StandardCharsets.UTF_8);
        if (secreto.isBlank() || bytes.length < 32) {
            throw new IllegalArgumentException(
                    "Define BARBERIA_JWT_SECRET: texto no vacío de al menos 32 bytes UTF-8 (32 caracteres ASCII).");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey clave) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(clave));
    }

    // Solo acepta HS256 con nuestra clave, nuestro emisor y una expiración vigente (sin margen de reloj).
    @Bean
    JwtDecoder jwtDecoder(SecretKey clave, @Value("${barberia.jwt.issuer}") String emisor) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator(emisor),
                new JwtClaimValidator<Object>("exp", valor -> valor != null)));
        return decoder;
    }

    // El rol viaja en la reclamación "rol" (admin o barbero) y se convierte en ROLE_ADMIN o ROLE_BARBERO.
    // El nombre del usuario autenticado es "sub", el correo: Principal.getName() devuelve el correo.
    @Bean
    JwtAuthenticationConverter convertidorJwt() {
        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(jwt -> {
            String rol = jwt.getClaimAsString("rol");
            return rol == null ? List.of() : List.of(autoridad(rol));
        });
        return convertidor;
    }

    // admin -> ROLE_ADMIN, barbero -> ROLE_BARBERO. También lo usa el directorio de cuentas.
    static SimpleGrantedAuthority autoridad(String rol) {
        return new SimpleGrantedAuthority("ROLE_" + rol.toUpperCase(Locale.ROOT));
    }

    /* =============================================================
       2. REGLAS: los filtros las aplican antes de llegar al controller.
       ============================================================= */
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, JwtAuthenticationConverter convertidorJwt) throws Exception {
        // A-06: 401 y 403 con el mismo formato JSON que el resto de la API.
        AuthenticationEntryPoint sinAutenticar = (peticion, respuesta, e) -> {
            respuesta.setHeader("WWW-Authenticate", "Bearer");
            ErroresApi.escribir(respuesta, 401, "Inicia sesión para continuar.");
        };
        AccessDeniedHandler sinPermiso = (peticion, respuesta, e) ->
                ErroresApi.escribir(respuesta, 403, "No tienes permiso para esta operación.");

        return http
                // API con Bearer explícito: no hay cookie de sesión, así que no hace falta CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(reglas -> reglas

                        // Permitir el procesamiento de errores.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()

                        // Permitir el acceso a los archivos del frontend y a la API pública.
                        .requestMatchers("/", "/index.html", "/admin.html", "/barbero.html",
                                "/css/**", "/img/**", "/js/**", "/error", "/api/publico/**").permitAll()

                        // Swagger UI y la especificación OpenAPI. Solo existen si springdoc está
                        // habilitado (perfil local); en los demás perfiles responden 404.
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs", "/v3/api-docs/**").permitAll()

                        // Inicio de sesión (emite el JWT) y consulta de la identidad (requiere el JWT).
                        .requestMatchers(HttpMethod.POST, "/api/sesion").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/sesion").authenticated()

                        // Paneles por rol.
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/barbero/**").hasRole("BARBERO")

                        // Bloquear las demás peticiones.
                        .anyRequest().denyAll())
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(sinAutenticar).accessDeniedHandler(sinPermiso))
                // Valida el encabezado Authorization: Bearer <token> en cada petición.
                .oauth2ResourceServer(recurso -> recurso
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(convertidorJwt))
                        .authenticationEntryPoint(sinAutenticar).accessDeniedHandler(sinPermiso))
                .build();
    }
}
