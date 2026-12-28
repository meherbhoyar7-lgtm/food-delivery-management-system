package com.fooddelivery.config;

import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.EnableMongoAuditing;

/**
 * Isolates MongoDB auditing and driver timeout hardening from {@code @SpringBootApplication}
 * so web-slice tests ({@code @WebMvcTest}) can run without bootstrapping MongoDB.
 */
@Configuration
@EnableMongoAuditing
public class MongoConfig {

    @Bean
    public MongoClientSettingsBuilderCustomizer mongoTimeoutSettingsCustomizer(
            @Value("${app.mongodb.connect-timeout-ms:10000}") int connectTimeoutMs,
            @Value("${app.mongodb.read-timeout-ms:15000}") int readTimeoutMs,
            @Value("${app.mongodb.server-selection-timeout-ms:10000}") int serverSelectionTimeoutMs
    ) {
        int safeConnect = Math.max(1000, connectTimeoutMs);
        int safeRead = Math.max(1000, readTimeoutMs);
        int safeSelection = Math.max(1000, serverSelectionTimeoutMs);

        return settings -> settings
                .applyToSocketSettings(socket -> socket
                        .connectTimeout(safeConnect, TimeUnit.MILLISECONDS)
                        .readTimeout(safeRead, TimeUnit.MILLISECONDS))
                .applyToClusterSettings(cluster -> cluster
                        .serverSelectionTimeout(safeSelection, TimeUnit.MILLISECONDS));
    }
}
