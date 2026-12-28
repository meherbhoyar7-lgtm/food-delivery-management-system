package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.CartItem;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Response projection for an individual item inside a customer's cart.
 */
@Schema(description = "Cart item response")
public record CartItemResponse(
        @Schema(description = "Food item ID")
        String foodItemId,
        @Schema(description = "Food item name snapshot", example = "Hyderabadi Chicken Biryani")
        String foodItemName,
        @Schema(description = "Quantity", example = "2")
        int quantity,
        @Schema(description = "Backend-verified unit price snapshot", example = "299.00")
        BigDecimal unitPrice,
        @Schema(description = "Backend-calculated line subtotal", example = "598.00")
        BigDecimal lineSubtotal
) {

    public static CartItemResponse from(CartItem item) {
        return new CartItemResponse(
                item.getFoodItemId(),
                item.getFoodItemName(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineSubtotal()
        );
    }
}
