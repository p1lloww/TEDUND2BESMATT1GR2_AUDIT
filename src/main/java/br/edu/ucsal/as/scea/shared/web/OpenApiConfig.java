package br.edu.ucsal.as.scea.shared.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI/Swagger documentation of the REST API (GES-06, RNF028).
 *
 * <p>UI at {@code /swagger-ui.html} and JSON at {@code /v3/api-docs}. Both are turned off by the
 * {@code prod} profile (see application-prod.yaml).
 */
@Configuration
public class OpenApiConfig {

    public static final String JWT_SCHEME = "bearer-jwt";

    @Bean
    public OpenAPI sceaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("SCEA - API do Back-End")
                        .version("v1")
                        .description("""
                                API REST do Sistema de Controle de Espaços Acadêmicos.

                                Todo erro segue o mesmo formato (`ApiError`), com mensagens em português \
                                e a lista `fields` no formato (field, message)."""))
                .components(new Components().addSecuritySchemes(JWT_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Token JWT obtido no login (D09).")))
                .addSecurityItem(new SecurityRequirement().addList(JWT_SCHEME));
    }
}
