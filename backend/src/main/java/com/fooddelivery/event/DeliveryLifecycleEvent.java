package com.fooddelivery.event;

import com.fooddelivery.domain.enums.DeliveryEventType;
import java.time.Instant;

/**
 * Lightweight internal delivery lifecycle event published strictly after database persistence succeeds.
 */
public record DeliveryLifecycleEvent(
        DeliveryEventType eventType,
        String orderId,
        String orderNumber,
        String assignmentId,
        String deliveryPartnerId,
        String restaurantId,
        String customerId,
        String detail,
        Instant occurredAt
) {
}
