package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating the quantity of an existing cart item.
 */
@Schema(description = "Update cart item quantity request")
public record UpdateCartItemRequest(
        @Schema(description = "New positive quantity for the item (1 to 50)", example = "3")
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 50, message = "Quantity per item cannot exceed 50")
        Integer quantity
) {
}
