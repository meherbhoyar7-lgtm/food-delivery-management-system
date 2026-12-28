package com.fooddelivery.event;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import java.time.Instant;

/**
 * Internal domain event emitted strictly after a validated order lifecycle transition persists.
 */
public record OrderStatusChangedEvent(
        String orderId,
        String orderNumber,
        String customerId,
        String restaurantId,
        String restaurantName,
        OrderStatus previousStatus,
        OrderStatus newStatus,
        String changedByUserId,
        Role changedByRole,
        String note,
        Instant occurredAt
) {
}
