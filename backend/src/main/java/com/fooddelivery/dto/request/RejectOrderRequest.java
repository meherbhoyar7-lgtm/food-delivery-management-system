package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Mandatory rejection reason payload when a restaurant declines an incoming or confirmed order.
 */
@Schema(description = "Restaurant order rejection request")
public record RejectOrderRequest(
        @Schema(description = "Meaningful reason for rejecting the order", example = "Fresh ingredients for this dish are out of stock")
        @NotBlank(message = "Rejection reason is required")
        @Size(min = 5, max = 300, message = "Rejection reason must be between 5 and 300 characters")
        String reason
) {
}
