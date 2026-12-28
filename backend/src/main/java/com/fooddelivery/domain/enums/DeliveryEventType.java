package com.fooddelivery.domain.enums;

/**
 * Internal delivery domain event types emitted strictly after persistence succeeds.
 */
public enum DeliveryEventType {
    PARTNER_ASSIGNED,
    ASSIGNMENT_ACCEPTED,
    ASSIGNMENT_REJECTED,
    ORDER_PICKED_UP,
    ORDER_DELIVERED,
    PARTNER_REASSIGNED,
    ASSIGNMENT_CANCELLED,
    NO_PARTNER_AVAILABLE
}
