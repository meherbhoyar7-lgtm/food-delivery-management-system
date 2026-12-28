package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload for creating or updating a food item inside a menu.
 */
@Schema(description = "Food item creation or update payload")
public record FoodItemRequest(
        @Schema(description = "Dish name", example = "Hyderabadi Chicken Biryani")
        @NotBlank(message = "Food item name is required")
        @Size(min = 2, max = 120, message = "Name must be between 2 and 120 characters")
        String name,

        @Schema(description = "Dish description", example = "Slow-cooked basmati rice with saffron and spices")
        @Size(max = 1000, message = "Description must not exceed 1000 characters")
        String description,

        @Schema(description = "Food category", example = "Main Course")
        @NotBlank(message = "Category is required")
        @Size(min = 2, max = 60, message = "Category must be between 2 and 60 characters")
        String category,

        @Schema(description = "Unit price (must be positive)", example = "299.00")
        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.01", message = "Price must be positive")
        BigDecimal price,

        @Schema(description = "Optional image URL", example = "https://cdn.example.com/images/biryani.jpg")
        @Size(max = 500, message = "Image URL must not exceed 500 characters")
        String imageUrl,

        @Schema(description = "Whether the dish is vegetarian", example = "false")
        @NotNull(message = "Vegetarian flag is required")
        Boolean vegetarian,

        @Schema(description = "Whether the dish is currently available", example = "true")
        Boolean available,

        @Schema(description = "Estimated preparation time in minutes", example = "25")
        @NotNull(message = "Preparation time is required")
        @Positive(message = "Preparation time must be positive")
        Integer preparationTimeMinutes
) {
}
