package com.fooddelivery.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;

class OpenApiConfigTest {

    @Test
    void openApiBeanConfiguresExpectedMetadata() {
        OpenApiConfig config = new OpenApiConfig();

        OpenAPI openApi = config.foodDeliveryOpenApi();

        assertThat(openApi.getInfo()).isNotNull();
        assertThat(openApi.getInfo().getTitle()).isEqualTo("Food Delivery Order Management System API");
        assertThat(openApi.getInfo().getVersion()).isEqualTo("v1");
    }
}
