package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Optional reason payload for customer-initiated order cancellation.
 */
@Schema(description = "Optional order cancellation payload")
public record CancelOrderRequest(
        @Schema(description = "Optional cancellation reason", example = "Changed delivery plans")
        @Size(max = 300, message = "Cancellation reason must not exceed 300 characters")
        String reason
) {
}
