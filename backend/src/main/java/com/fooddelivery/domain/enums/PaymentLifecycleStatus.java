package com.fooddelivery.domain.enums;

/**
 * Granular lifecycle states for an individual Razorpay payment transaction attempt.
 */
public enum PaymentLifecycleStatus {
    CREATED,
    PENDING,
    AUTHORIZED,
    CAPTURED,
    FAILED,
    REFUND_PENDING,
    PARTIALLY_REFUNDED,
    REFUNDED
}
