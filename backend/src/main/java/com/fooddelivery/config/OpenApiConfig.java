package com.fooddelivery.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures OpenAPI 3 / Swagger UI documentation metadata.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI foodDeliveryOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Food Delivery Order Management System API")
                        .version("v1")
                        .description("REST API for the Food Delivery Order Management System "
                                + "(Spring Boot, MongoDB Atlas, OOP Layered Architecture, and Custom DSA).")
                        .contact(new Contact().name("Food Delivery Engineering")));
    }
}
