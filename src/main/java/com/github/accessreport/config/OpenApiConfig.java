package com.github.accessreport.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        final String securitySchemeName = "BearerAuth";
        return new OpenAPI()
            .info(new Info()
                .title("GitHub Access Report API")
                .description("Generates access reports showing which users can access which repositories " +
                    "within a GitHub organization. Supports orgs with 100+ repos and 1000+ users.")
                .version("1.0.0")
                .contact(new Contact()
                    .name("GitHub Access Report")
                    .url("https://github.com"))
                .license(new License().name("MIT")))
            .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
            .components(new Components()
                .addSecuritySchemes(securitySchemeName, new SecurityScheme()
                    .name(securitySchemeName)
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("GitHub PAT / GitHub App token")
                    .description("GitHub Personal Access Token or GitHub App installation token. " +
                        "Configure via GITHUB_TOKEN environment variable.")));
    }
}
