package com.fooddelivery.domain.model;

import com.fooddelivery.dsa.map.CustomHashMap;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Persistent active shopping cart stored in the {@code carts} MongoDB collection.
 * Enforces a strict single-customer, single-restaurant invariant with optimistic locking.
 */
@Document(collection = "carts")
public class Cart extends BaseDocument {

    public static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Indexed(unique = true)
    private String customerId;

    @Indexed
    private String restaurantId;

    private String restaurantName;

    private List<CartItem> items = new ArrayList<>();

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal subtotal = ZERO_AMOUNT;

    private int totalItemCount;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal totalAmount = ZERO_AMOUNT;

    @Version
    private Long version;

    protected Cart() {
    }

    private Cart(String customerId) {
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        clear();
    }

    public static Cart createEmpty(String customerId) {
        return new Cart(customerId);
    }

    public boolean isOwnedBy(String candidateCustomerId) {
        return customerId != null && customerId.equals(candidateCustomerId);
    }

    public boolean isEmpty() {
        return items == null || items.isEmpty();
    }

    public void assignRestaurant(String restaurantId, String restaurantName) {
        this.restaurantId = Objects.requireNonNull(restaurantId, "restaurantId must not be null");
        this.restaurantName = restaurantName != null ? restaurantName.trim() : null;
    }

    public void replaceItemsAndRecalculate(List<CartItem> updatedItems) {
        CustomHashMap<String, CartItem> byFoodItemId = new CustomHashMap<>();
        List<String> insertionOrder = new ArrayList<>();
        for (CartItem candidate : updatedItems) {
            if (candidate == null) {
                continue;
            }
            CartItem existing = byFoodItemId.get(candidate.getFoodItemId());
            if (existing == null) {
                CartItem copy = CartItem.create(
                        candidate.getFoodItemId(),
                        candidate.getFoodItemName(),
                        candidate.getQuantity(),
                        candidate.getUnitPrice()
                );
                byFoodItemId.put(candidate.getFoodItemId(), copy);
                insertionOrder.add(candidate.getFoodItemId());
            } else {
                existing.updateSnapshot(
                        candidate.getFoodItemName(),
                        existing.getQuantity() + candidate.getQuantity(),
                        candidate.getUnitPrice()
                );
            }
        }

        List<CartItem> normalized = new ArrayList<>(insertionOrder.size());
        BigDecimal computedSubtotal = ZERO_AMOUNT;
        int count = 0;

        for (String itemId : insertionOrder) {
            CartItem item = byFoodItemId.get(itemId);
            if (item != null) {
                normalized.add(item);
                computedSubtotal = computedSubtotal.add(item.getLineSubtotal());
                count += item.getQuantity();
            }
        }

        this.items = normalized;
        if (this.items.isEmpty()) {
            this.restaurantId = null;
            this.restaurantName = null;
        }
        this.subtotal = computedSubtotal.setScale(2, RoundingMode.HALF_UP);
        this.totalItemCount = count;
        this.totalAmount = this.subtotal;
    }

    public void clear() {
        this.restaurantId = null;
        this.restaurantName = null;
        this.items = new ArrayList<>();
        this.subtotal = ZERO_AMOUNT;
        this.totalItemCount = 0;
        this.totalAmount = ZERO_AMOUNT;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public int getTotalItemCount() {
        return totalItemCount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Long getVersion() {
        return version;
    }
}
