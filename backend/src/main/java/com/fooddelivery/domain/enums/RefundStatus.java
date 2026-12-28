package com.fooddelivery.domain.enums;

/**
 * Lifecycle states for a Razorpay refund operation recorded under a captured payment.
 */
public enum RefundStatus {
    PENDING,
    PROCESSED,
    FAILED
}
