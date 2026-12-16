package com.barberiaroyal.barberia.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentación OpenAPI 3 y Swagger UI (springdoc).
 * Swagger UI: /swagger-ui.html · Especificación JSON: /v3/api-docs.
 * Para probar rutas protegidas: POST /api/sesion, copia el accessToken y pégalo en "Authorize".
 */
@Configuration
class ConfiguracionOpenApi {

    static final String ESQUEMA_JWT = "bearerJwt";

    @Bean
    OpenAPI documentacionApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Barbería Royal API")
                        .version("v1")
                        .description("""
                                API de reservas y paneles de la Barbería Royal.

                                - **Público** y `POST /api/sesion`: sin token.
                                - **Admin** (`/api/admin/**`): token de una cuenta con rol `admin`.
                                - **Barbero** (`/api/barbero/**`): token de una cuenta con rol `barbero`.

                                Inicia sesión con `POST /api/sesion`, copia `accessToken` y pégalo en **Authorize** \
                                (sin el prefijo `Bearer`)."""))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Token HS256 emitido por POST /api/sesion.")));
    }

    // Marca con candado solo las operaciones que exigen token, con las mismas reglas que ConfiguracionLocal:
    // /api/publico/** y POST /api/sesion quedan abiertas.
    @Bean
    OpenApiCustomizer candadoEnRutasProtegidas() {
        return api -> api.getPaths().forEach((ruta, operaciones) -> {
            if (ruta.startsWith("/api/publico/")) return;
            operaciones.readOperationsMap().forEach((metodo, operacion) -> {
                boolean login = ruta.equals("/api/sesion") && metodo.name().equals("POST");
                if (!login) operacion.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
            });
        });
    }
}
