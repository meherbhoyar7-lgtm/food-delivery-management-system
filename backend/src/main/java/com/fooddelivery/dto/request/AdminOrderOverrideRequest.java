package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Administrative order override payload requiring an explicit justified target stage and reason.
 */
@Schema(description = "Admin order status override request")
public record AdminOrderOverrideRequest(
        @Schema(description = "Target order lifecycle status", example = "CANCELLED")
        @NotNull(message = "Target status is required")
        OrderStatus targetStatus,

        @Schema(description = "Detailed administrative reason recorded in order history and audit logs",
                example = "Cancelled following verified merchant closure and customer support escalation")
        @NotBlank(message = "Administrative override reason is required")
        @Size(min = 10, max = 300, message = "Override reason must be between 10 and 300 characters")
        String reason
) {
}
