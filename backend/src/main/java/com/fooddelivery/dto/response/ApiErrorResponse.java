package com.fooddelivery.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Standardized sanitized error response returned by {@code GlobalExceptionHandler}.
 */
@Schema(description = "Sanitized API error response")
public record ApiErrorResponse(
        @Schema(description = "UTC timestamp when the error occurred")
        Instant timestamp,
        @Schema(description = "HTTP status code", example = "500")
        int status,
        @Schema(description = "HTTP status reason phrase", example = "Internal Server Error")
        String error,
        @Schema(description = "Safe client-facing message")
        String message,
        @Schema(description = "Request path", example = "/api/health")
        String path
) {
}
