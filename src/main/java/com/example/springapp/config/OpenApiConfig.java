package com.example.springapp.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadata for the generated OpenAPI document.
 * Spec: /v3/api-docs  ·  Swagger UI: /swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI bankAppOpenApi() {
        return new OpenAPI().info(new Info()
                .title("The Bank of Milk Snatcher Thatcher API")
                .version("1.0.0")
                .description("Customers, accounts, deposits/withdrawals, transactions and transfers."));
    }
}
