package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Restaurant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Public-safe representation of a {@link FoodItem}, optionally enriched with verified parent kitchen metadata.
 */
@Schema(description = "Food item response")
public record FoodItemResponse(
        @Schema(description = "Food item ID")
        String id,
        @Schema(description = "Parent restaurant ID")
        String restaurantId,
        @Schema(description = "Parent menu ID")
        String menuId,
        @Schema(description = "Dish name", example = "Hyderabadi Chicken Biryani")
        String name,
        @Schema(description = "Dish description")
        String description,
        @Schema(description = "Dish category", example = "Main Course")
        String category,
        @Schema(description = "Unit price", example = "299.00")
        BigDecimal price,
        @Schema(description = "Image URL")
        String imageUrl,
        @Schema(description = "Whether the dish is vegetarian", example = "false")
        boolean vegetarian,
        @Schema(description = "Whether the dish is available", example = "true")
        boolean available,
        @Schema(description = "Preparation time in minutes", example = "25")
        int preparationTimeMinutes,
        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,
        @Schema(description = "Last update timestamp (UTC)")
        Instant updatedAt,
        @Schema(description = "Verified parent restaurant name")
        String restaurantName,
        @Schema(description = "Verified parent restaurant city")
        String city,
        @Schema(description = "Verified parent restaurant state")
        String state,
        @Schema(description = "Verified parent restaurant locality")
        String locality
) {

    public FoodItemResponse(
            String id,
            String restaurantId,
            String menuId,
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean vegetarian,
            boolean available,
            int preparationTimeMinutes,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, restaurantId, menuId, name, description, category, price, imageUrl,
                vegetarian, available, preparationTimeMinutes, createdAt, updatedAt,
                null, null, null, null
        );
    }

    public static FoodItemResponse from(FoodItem item) {
        return new FoodItemResponse(
                item.getId(),
                item.getRestaurantId(),
                item.getMenuId(),
                item.getName(),
                item.getDescription(),
                item.getCategory(),
                item.getPrice(),
                item.getImageUrl(),
                item.isVegetarian(),
                item.isAvailable(),
                item.getPreparationTimeMinutes(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }

    public static FoodItemResponse from(FoodItem item, Restaurant parentRestaurant) {
        if (parentRestaurant == null) {
            return from(item);
        }
        return new FoodItemResponse(
                item.getId(),
                item.getRestaurantId(),
                item.getMenuId(),
                item.getName(),
                item.getDescription(),
                item.getCategory(),
                item.getPrice(),
                item.getImageUrl(),
                item.isVegetarian(),
                item.isAvailable(),
                item.getPreparationTimeMinutes(),
                item.getCreatedAt(),
                item.getUpdatedAt(),
                parentRestaurant.getRestaurantName(),
                parentRestaurant.getCity(),
                parentRestaurant.getState(),
                parentRestaurant.getLocality()
        );
    }
}
