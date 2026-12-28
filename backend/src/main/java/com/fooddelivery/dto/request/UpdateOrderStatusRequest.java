package com.fooddelivery.dto.request;

import com.fooddelivery.domain.enums.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload used by an authenticated restaurant owner to advance or reject an order.
 */
@Schema(description = "Restaurant order status transition request")
public record UpdateOrderStatusRequest(
        @Schema(description = "Target lifecycle status", example = "CONFIRMED")
        @NotNull(message = "Target order status is required")
        OrderStatus status,

        @Schema(description = "Optional note recorded in order status history", example = "Order accepted by kitchen")
        @Size(max = 300, message = "Status note must not exceed 300 characters")
        String note
) {
}
