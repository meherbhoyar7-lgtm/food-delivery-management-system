package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for toggling whether a restaurant is accepting orders.
 */
@Schema(description = "Restaurant order-acceptance status update")
public record RestaurantStatusRequest(
        @Schema(description = "Whether the restaurant is accepting orders", example = "false")
        @NotNull(message = "acceptingOrders is required")
        Boolean acceptingOrders
) {
}
