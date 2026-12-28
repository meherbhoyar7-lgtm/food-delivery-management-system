package com.fooddelivery.domain.model;

import java.math.BigDecimal;
import java.util.Objects;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Persistent food item stored in the {@code food_items} MongoDB collection.
 */
@Document(collection = "food_items")
@CompoundIndex(name = "idx_food_items_restaurant_available", def = "{'restaurantId': 1, 'available': 1}")
@CompoundIndex(name = "idx_food_items_filter", def = "{'available': 1, 'category': 1, 'vegetarian': 1, 'price': 1}")
public class FoodItem extends BaseDocument {

    @Indexed
    private String restaurantId;

    @Indexed
    private String menuId;

    @Indexed
    private String name;

    private String description;

    private String category;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal price;

    private String imageUrl;

    private boolean vegetarian;

    private boolean available;

    private int preparationTimeMinutes;

    protected FoodItem() {
    }

    private FoodItem(
            String restaurantId,
            String menuId,
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean vegetarian,
            boolean available,
            int preparationTimeMinutes
    ) {
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        this.menuId = Objects.requireNonNull(menuId, "menuId must not be null");
        updateDetails(name, description, category, price, imageUrl, vegetarian, available, preparationTimeMinutes);
    }

    public static FoodItem create(
            String restaurantId,
            String menuId,
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean vegetarian,
            boolean available,
            int preparationTimeMinutes
    ) {
        return new FoodItem(
                restaurantId,
                menuId,
                name,
                description,
                category,
                price,
                imageUrl,
                vegetarian,
                available,
                preparationTimeMinutes
        );
    }

    public void updateDetails(
            String name,
            String description,
            String category,
            BigDecimal price,
            String imageUrl,
            boolean vegetarian,
            boolean available,
            int preparationTimeMinutes
    ) {
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
        if (preparationTimeMinutes <= 0) {
            throw new IllegalArgumentException("preparationTimeMinutes must be positive");
        }
        this.name = Objects.requireNonNull(name, "name must not be null").trim();
        this.description = description != null ? description.trim() : "";
        this.category = Objects.requireNonNull(category, "category must not be null").trim();
        this.price = price;
        this.imageUrl = imageUrl != null ? imageUrl.trim() : "";
        this.vegetarian = vegetarian;
        this.available = available;
        this.preparationTimeMinutes = preparationTimeMinutes;
    }

    public void updateAvailability(boolean available) {
        this.available = available;
    }

    public boolean belongsToRestaurant(String candidateRestaurantId) {
        return restaurantId != null && restaurantId.equals(candidateRestaurantId);
    }

    public boolean belongsToMenu(String candidateMenuId) {
        return menuId != null && menuId.equals(candidateMenuId);
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getMenuId() {
        return menuId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public boolean isVegetarian() {
        return vegetarian;
    }

    public boolean isAvailable() {
        return available;
    }

    public int getPreparationTimeMinutes() {
        return preparationTimeMinutes;
    }
}
