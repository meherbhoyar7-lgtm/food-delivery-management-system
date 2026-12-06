package com.fooddelivery.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.Map;

/**
 * Standardized sanitized error response returned by {@code GlobalExceptionHandler} and security handlers.
 */
@Schema(description = "Sanitized API error response")
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ApiErrorResponse(
        @Schema(description = "UTC timestamp when the error occurred")
        Instant timestamp,
        @Schema(description = "HTTP status code", example = "400")
        int status,
        @Schema(description = "HTTP status reason phrase", example = "Bad Request")
        String error,
        @Schema(description = "Safe client-facing message")
        String message,
        @Schema(description = "Request path", example = "/api/auth/register")
        String path,
        @Schema(description = "Optional per-field validation errors")
        Map<String, String> validationErrors
) {

    public ApiErrorResponse(
            Instant timestamp,
            int status,
            String error,
            String message,
            String path
    ) {
        this(timestamp, status, error, message, path, null);
    }
}
