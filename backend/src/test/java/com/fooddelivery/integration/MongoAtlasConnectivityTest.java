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

/**
 * Live MongoDB Atlas + OpenAPI integration check.
 * Executes only when {@code MONGODB_URI} is exported in the environment.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "MONGODB_URI", matches = ".+")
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
    void openApiSpecificationEndpointIsAvailable() {
        ResponseEntity<String> openApiResponse = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(openApiResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(openApiResponse.getBody()).contains("/api/health");
    }
}
