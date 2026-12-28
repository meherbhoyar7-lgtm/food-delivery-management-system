package com.fooddelivery.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fooddelivery.dto.response.HealthResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

/**
 * Live MongoDB Atlas + OpenAPI integration check.
 * Executes only when {@code MONGODB_URI} is exported in the environment.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
@TestPropertySource(properties = {
        "app.jwt.secret=${JWT_SECRET:dGVzdC1vbmx5LWp3dC1zZWNyZXQta2V5LWF0LWxlYXN0LTMyLWJ5dGVzLWZvci1qdW5pdA==}",
        "app.jwt.expiration=${JWT_EXPIRATION:3600000}"
})
class MongoAtlasConnectivityTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void healthEndpointPingsLiveMongoAtlasCluster() {
        ResponseEntity<HealthResponse> response = restTemplate.getForEntity("/api/health", HealthResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo("UP");
        assertThat(response.getBody().databaseStatus()).isEqualTo("UP");
        assertThat(response.getBody().database()).isEqualTo("food_delivery_db");
    }

    @Test
    void openApiSpecificationEndpointIsAvailableAndDocumentsAuthEndpoints() {
        ResponseEntity<String> openApiResponse = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(openApiResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(openApiResponse.getBody()).contains("/api/health");
        assertThat(openApiResponse.getBody()).contains("/api/auth/register");
        assertThat(openApiResponse.getBody()).contains("/api/auth/login");
        assertThat(openApiResponse.getBody()).contains("/api/users/me");
        assertThat(openApiResponse.getBody()).contains("/api/restaurants/search");
        assertThat(openApiResponse.getBody()).contains("/api/food-items/filter");
        assertThat(openApiResponse.getBody()).contains("/api/cart");
        assertThat(openApiResponse.getBody()).contains("/api/orders");
        assertThat(openApiResponse.getBody()).contains("/api/restaurant/orders");
        assertThat(openApiResponse.getBody()).contains("/api/admin/orders");
        assertThat(openApiResponse.getBody()).contains("/api/payments/create-order");
        assertThat(openApiResponse.getBody()).contains("/api/payments/verify");
        assertThat(openApiResponse.getBody()).contains("/api/payments/webhook");
        assertThat(openApiResponse.getBody()).contains("/api/admin/payments");
        assertThat(openApiResponse.getBody()).contains("/api/delivery/profile");
        assertThat(openApiResponse.getBody()).contains("/api/delivery/assignments");
        assertThat(openApiResponse.getBody()).contains("/api/admin/delivery-partners");
        assertThat(openApiResponse.getBody()).contains("/api/admin/delivery-assignments");
        assertThat(openApiResponse.getBody()).contains("/api/restaurant/delivery-assignments");
        assertThat(openApiResponse.getBody()).contains("/api/orders/{orderId}/delivery");
        assertThat(openApiResponse.getBody()).contains("bearerAuth");
    }
}
