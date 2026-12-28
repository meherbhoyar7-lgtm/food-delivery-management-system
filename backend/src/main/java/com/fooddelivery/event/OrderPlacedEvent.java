package com.fooddelivery.event;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Internal domain event emitted strictly after a new order is persisted and cart cleared safely.
 */
public record OrderPlacedEvent(
        String orderId,
        String orderNumber,
        String customerId,
        String restaurantId,
        String restaurantName,
        BigDecimal grandTotal,
        String currency,
        Instant occurredAt
) {
}
