package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for adding a food item to the authenticated customer's cart.
 * Prices, totals, and customer identity are never trusted from this DTO.
 */
@Schema(description = "Add item to cart request")
public record AddToCartRequest(
        @Schema(description = "MongoDB ObjectId of the food item", example = "675320ab9c8412f1a8901234")
        @NotBlank(message = "Food item ID is required")
        String foodItemId,

        @Schema(description = "Quantity to add (must be at least 1, max 50)", example = "2")
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 50, message = "Quantity per item cannot exceed 50")
        Integer quantity
) {
}
