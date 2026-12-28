package com.fooddelivery.domain.enums;

/**
 * Lifecycle states for a delivery assignment connecting an order to a delivery partner.
 */
public enum DeliveryAssignmentStatus {
    PENDING_ASSIGNMENT,
    ASSIGNED,
    ACCEPTED,
    REJECTED,
    PICKED_UP,
    DELIVERED,
    CANCELLED,
    EXPIRED;

    public boolean isActiveOpenState() {
        return this == PENDING_ASSIGNMENT || this == ASSIGNED || this == ACCEPTED || this == PICKED_UP;
    }
}
