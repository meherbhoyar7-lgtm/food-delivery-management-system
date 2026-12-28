package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Optional confirmation payload when an authenticated restaurant owner accepts an incoming order.
 */
@Schema(description = "Restaurant order acceptance payload")
public record AcceptOrderRequest(
        @Schema(description = "Optional kitchen note recorded in status history", example = "Accepted; preparing in ~15 mins")
        @Size(max = 300, message = "Note must not exceed 300 characters")
        String note
) {
}
