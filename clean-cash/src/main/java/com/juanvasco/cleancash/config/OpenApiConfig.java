package com.juanvasco.cleancash.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI metadata and the "session" security scheme shown in Swagger UI (/docs). */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

    /** Swagger UI at /docs. The "Authorize" button takes the JWT returned by /api/users/login. */
    @Bean
    OpenAPI cleanCashOpenApi() {
        return new OpenAPI()
                .info(new Info().title("CleanCash API").version("1.0.0")
                        .description("Personal finance API: bills, incomes, savings goals, reports "
                                + "and bank statement import. Spring Boot port of the FastAPI version."))
                .components(new Components().addSecuritySchemes("session", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("Session JWT. 'Authorization: JWT <token>' is also accepted.")));
    }
}
