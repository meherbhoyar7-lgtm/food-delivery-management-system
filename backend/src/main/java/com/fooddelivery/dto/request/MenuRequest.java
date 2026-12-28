package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for creating or updating a menu within a restaurant.
 */
@Schema(description = "Menu creation or update payload")
public record MenuRequest(
        @Schema(description = "Menu section name", example = "Chef Specials")
        @NotBlank(message = "Menu name is required")
        @Size(min = 2, max = 100, message = "Menu name must be between 2 and 100 characters")
        String menuName,

        @Schema(description = "Menu description", example = "Signature main courses and biryanis")
        @Size(max = 500, message = "Description must not exceed 500 characters")
        String description,

        @Schema(description = "Whether this menu is active", example = "true")
        Boolean active
) {
}
