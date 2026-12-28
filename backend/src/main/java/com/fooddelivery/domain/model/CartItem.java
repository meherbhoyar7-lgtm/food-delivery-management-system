package com.fooddelivery.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Embedded line item inside a customer's {@link Cart}.
 * Unit price and name are always sourced from authoritative MongoDB {@link FoodItem} records.
 */
public class CartItem {

    private String foodItemId;

    private String foodItemName;

    private int quantity;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal unitPrice;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal lineSubtotal;

    protected CartItem() {
    }

    private CartItem(String foodItemId, String foodItemName, int quantity, BigDecimal unitPrice) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("unitPrice must be positive");
        }
        this.foodItemId = Objects.requireNonNull(foodItemId, "foodItemId must not be null");
        this.foodItemName = Objects.requireNonNull(foodItemName, "foodItemName must not be null").trim();
        this.quantity = quantity;
        this.unitPrice = unitPrice.setScale(2, RoundingMode.HALF_UP);
        this.lineSubtotal = this.unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public static CartItem create(String foodItemId, String foodItemName, int quantity, BigDecimal unitPrice) {
        return new CartItem(foodItemId, foodItemName, quantity, unitPrice);
    }

    public void updateSnapshot(String foodItemName, int newQuantity, BigDecimal freshUnitPrice) {
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (freshUnitPrice == null || freshUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("unitPrice must be positive");
        }
        this.foodItemName = Objects.requireNonNull(foodItemName, "foodItemName must not be null").trim();
        this.quantity = newQuantity;
        this.unitPrice = freshUnitPrice.setScale(2, RoundingMode.HALF_UP);
        this.lineSubtotal = this.unitPrice.multiply(BigDecimal.valueOf(newQuantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public String getFoodItemId() {
        return foodItemId;
    }

    public String getFoodItemName() {
        return foodItemName;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineSubtotal() {
        return lineSubtotal;
    }
}
