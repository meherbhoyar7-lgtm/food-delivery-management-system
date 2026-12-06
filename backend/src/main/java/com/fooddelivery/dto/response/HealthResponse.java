package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Standardized health check payload reporting application and MongoDB Atlas ping status.
 */
@Schema(description = "Service and MongoDB Atlas connectivity status")
public record HealthResponse(
        @Schema(description = "Overall service health", example = "UP")
        String status,
        @Schema(description = "Spring application identifier", example = "food-delivery-backend")
        String application,
        @Schema(description = "Configured MongoDB database name", example = "food_delivery_db")
        String database,
        @Schema(description = "MongoDB ping status", example = "UP")
        String databaseStatus,
        @Schema(description = "Database ping round-trip duration in milliseconds", example = "42")
        long pingLatencyMs,
        @Schema(description = "UTC timestamp of health check evaluation")
        Instant timestamp
) {
}
