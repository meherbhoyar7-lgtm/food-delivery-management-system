package com.fooddelivery.service.impl;

import com.fooddelivery.dto.response.HealthResponse;
import com.fooddelivery.service.HealthService;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Service;

/**
 * Verifies MongoDB Atlas connectivity by executing a real {@code { ping: 1 }} database command.
 */
@Service
public class MongoHealthServiceImpl implements HealthService {

    private static final Logger log = LoggerFactory.getLogger(MongoHealthServiceImpl.class);
    private static final String STATUS_UP = "UP";
    private static final String STATUS_DOWN = "DOWN";

    private final MongoTemplate mongoTemplate;
    private final String applicationName;
    private final String configuredDatabase;

    public MongoHealthServiceImpl(
            MongoTemplate mongoTemplate,
            @Value("${spring.application.name:food-delivery-backend}") String applicationName,
            @Value("${spring.data.mongodb.database:food_delivery_db}") String configuredDatabase
    ) {
        this.mongoTemplate = mongoTemplate;
        this.applicationName = applicationName;
        this.configuredDatabase = configuredDatabase;
    }

    @Override
    public HealthResponse checkHealth() {
        long startNanos = System.nanoTime();
        String databaseName = configuredDatabase;
        boolean databaseUp = false;

        try {
            databaseName = mongoTemplate.getDb().getName();
            Document pingResult = mongoTemplate.executeCommand(new Document("ping", 1));
            Object okValue = pingResult != null ? pingResult.get("ok") : null;
            databaseUp = okValue instanceof Number number && number.doubleValue() == 1.0;
        } catch (DataAccessException ex) {
            log.warn("MongoDB Atlas ping failed ({})", ex.getClass().getSimpleName());
        } catch (RuntimeException ex) {
            log.warn("MongoDB Atlas health check error ({})", ex.getClass().getSimpleName());
        }

        long latencyMs = Math.max(0L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
        String status = databaseUp ? STATUS_UP : STATUS_DOWN;

        return new HealthResponse(
                status,
                applicationName,
                databaseName,
                status,
                latencyMs,
                Instant.now()
        );
    }
}
