package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating availability of a food item.
 */
@Schema(description = "Food item availability update")
public record FoodItemAvailabilityRequest(
        @Schema(description = "Whether the dish is available for ordering", example = "true")
        @NotNull(message = "available is required")
        Boolean available
) {
}
