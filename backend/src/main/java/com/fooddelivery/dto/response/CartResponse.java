package com.fooddelivery.dto.response;

import com.fooddelivery.domain.model.Cart;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Response projection representing a customer's single active cart.
 */
@Schema(description = "Customer shopping cart response")
public record CartResponse(
        @Schema(description = "Cart ID")
        String id,
        @Schema(description = "Authenticated customer ID")
        String customerId,
        @Schema(description = "Single associated restaurant ID (null when empty)")
        String restaurantId,
        @Schema(description = "Restaurant name snapshot (null when empty)")
        String restaurantName,
        @Schema(description = "Cart items")
        List<CartItemResponse> items,
        @Schema(description = "Backend-calculated item subtotal", example = "598.00")
        BigDecimal subtotal,
        @Schema(description = "Total unit count across items", example = "2")
        int totalItemCount,
        @Schema(description = "Backend-calculated cart total amount", example = "598.00")
        BigDecimal totalAmount,
        @Schema(description = "Optimistic lock version")
        Long version,
        @Schema(description = "Creation timestamp (UTC)")
        Instant createdAt,
        @Schema(description = "Last update timestamp (UTC)")
        Instant updatedAt
) {

    public static CartResponse from(Cart cart) {
        List<CartItemResponse> mappedItems = cart.getItems().stream()
                .map(CartItemResponse::from)
                .toList();
        return new CartResponse(
                cart.getId(),
                cart.getCustomerId(),
                cart.getRestaurantId(),
                cart.getRestaurantName(),
                mappedItems,
                cart.getSubtotal(),
                cart.getTotalItemCount(),
                cart.getTotalAmount(),
                cart.getVersion(),
                cart.getCreatedAt(),
                cart.getUpdatedAt()
        );
    }

    public static CartResponse emptyForCustomer(String customerId) {
        return new CartResponse(
                null,
                customerId,
                null,
                null,
                List.of(),
                Cart.ZERO_AMOUNT,
                0,
                Cart.ZERO_AMOUNT,
                null,
                null,
                null
        );
    }
}
