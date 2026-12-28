package com.fooddelivery.domain.enums;

/**
 * Payment settlement status associated with an order.
 */
public enum PaymentStatus {
    PENDING,
    PAID,
    PARTIALLY_REFUNDED,
    FAILED,
    REFUNDED
}
