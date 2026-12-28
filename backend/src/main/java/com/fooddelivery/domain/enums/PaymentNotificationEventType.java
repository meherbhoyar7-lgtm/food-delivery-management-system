package com.fooddelivery.domain.enums;

/**
 * Payment and refund lifecycle domain event triggers consumed by notification listeners.
 */
public enum PaymentNotificationEventType {
    PAYMENT_CAPTURED,
    PAYMENT_FAILED,
    REFUND_INITIATED,
    REFUND_PROCESSED,
    REFUND_FAILED
}
