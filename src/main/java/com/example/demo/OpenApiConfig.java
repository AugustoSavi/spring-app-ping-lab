package com.example.demo;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadata for the generated spec ({@code /v3/api-docs}). The committed
 * contract is {@code src/main/resources/openapi.yaml}; values here must
 * match it (title/version are asserted by {@code OpenApiContractTests}).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI springPingOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Spring Ping Lab API")
                .version("1.0.0")
                .description("Probe contract of the homelab Spring app: GET /ping -> pong, "
                        + "GET /whoami -> pong from <pod>. Spec-first source: openapi.yaml "
                        + "(this served spec must mirror it; drift fails CI)."));
    }
}
