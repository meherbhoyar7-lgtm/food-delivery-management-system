package com.fooddelivery.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Immutable ordered line-item snapshot captured at order placement.
 */
public class OrderItem {

    private String foodItemId;

    private String foodItemName;

    private String category;

    private boolean vegetarian;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal unitPrice;

    private int quantity;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal itemSubtotal;

    protected OrderItem() {
    }

    private OrderItem(
            String foodItemId,
            String foodItemName,
            String category,
            boolean vegetarian,
            BigDecimal unitPrice,
            int quantity
    ) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("unitPrice must be positive");
        }
        this.foodItemId = Objects.requireNonNull(foodItemId, "foodItemId must not be null");
        this.foodItemName = Objects.requireNonNull(foodItemName, "foodItemName must not be null").trim();
        this.category = category != null ? category.trim() : "";
        this.vegetarian = vegetarian;
        this.unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        this.quantity = quantity;
        this.itemSubtotal = this.unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public static OrderItem snapshotFrom(FoodItem foodItem, int quantity) {
        return new OrderItem(
                foodItem.getId(),
                foodItem.getName(),
                foodItem.getCategory(),
                foodItem.isVegetarian(),
                foodItem.getPrice(),
                quantity
        );
    }

    public String getFoodItemId() {
        return foodItemId;
    }

    public String getFoodItemName() {
        return foodItemName;
    }

    public String getCategory() {
        return category;
    }

    public boolean isVegetarian() {
        return vegetarian;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getItemSubtotal() {
        return itemSubtotal;
    }
}
