package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.OrderItem;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Response projection for an immutable ordered line-item snapshot.
 */
@Schema(description = "Ordered item snapshot")
public record OrderItemResponse(
        String foodItemId,
        String foodItemName,
        String category,
        boolean vegetarian,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal itemSubtotal
) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getFoodItemId(),
                item.getFoodItemName(),
                item.getCategory(),
                item.isVegetarian(),
                item.getUnitPrice(),
                item.getQuantity(),
                item.getItemSubtotal()
        );
    }
}
