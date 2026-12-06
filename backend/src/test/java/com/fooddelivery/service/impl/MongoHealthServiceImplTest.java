package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fooddelivery.dto.response.HealthResponse;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;

class MongoHealthServiceImplTest {

    private MongoTemplate mongoTemplate;
    private MongoDatabase mongoDatabase;
    private MongoHealthServiceImpl healthService;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        mongoDatabase = mock(MongoDatabase.class);
        healthService = new MongoHealthServiceImpl(
                mongoTemplate,
                "food-delivery-backend",
                "food_delivery_db"
        );
    }

    @Test
    void checkHealthReturnsUpWhenMongoPingReturnsDoubleOne() {
        when(mongoTemplate.getDb()).thenReturn(mongoDatabase);
        when(mongoDatabase.getName()).thenReturn("food_delivery_db");
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenReturn(new Document("ok", 1.0));

        HealthResponse response = healthService.checkHealth();

        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.databaseStatus()).isEqualTo("UP");
        assertThat(response.database()).isEqualTo("food_delivery_db");
        assertThat(response.application()).isEqualTo("food-delivery-backend");
        assertThat(response.pingLatencyMs()).isGreaterThanOrEqualTo(0L);
        assertThat(response.timestamp()).isNotNull();
    }

    @Test
    void checkHealthReturnsUpWhenMongoPingReturnsIntegerOne() {
        when(mongoTemplate.getDb()).thenReturn(mongoDatabase);
        when(mongoDatabase.getName()).thenReturn("food_delivery_db");
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenReturn(new Document("ok", 1));

        HealthResponse response = healthService.checkHealth();

        assertThat(response.status()).isEqualTo("UP");
        assertThat(response.databaseStatus()).isEqualTo("UP");
    }

    @Test
    void checkHealthReturnsDownWhenPingReturnsNonOk() {
        when(mongoTemplate.getDb()).thenReturn(mongoDatabase);
        when(mongoDatabase.getName()).thenReturn("food_delivery_db");
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenReturn(new Document("ok", 0.0));

        HealthResponse response = healthService.checkHealth();

        assertThat(response.status()).isEqualTo("DOWN");
        assertThat(response.databaseStatus()).isEqualTo("DOWN");
    }

    @Test
    void checkHealthReturnsDownWithoutLeakingDetailsWhenMongoThrows() {
        when(mongoTemplate.getDb()).thenReturn(mongoDatabase);
        when(mongoDatabase.getName()).thenReturn("food_delivery_db");
        when(mongoTemplate.executeCommand(any(Document.class)))
                .thenThrow(new DataAccessResourceFailureException("Simulated Atlas failure"));

        HealthResponse response = healthService.checkHealth();

        assertThat(response.status()).isEqualTo("DOWN");
        assertThat(response.databaseStatus()).isEqualTo("DOWN");
        assertThat(response.database()).isEqualTo("food_delivery_db");
    }
}
