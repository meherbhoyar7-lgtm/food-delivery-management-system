package com.fooddelivery.event;

import com.fooddelivery.domain.enums.PaymentNotificationEventType;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Internal domain event emitted after payment capture, failure, or refund state updates persist.
 */
public record PaymentLifecycleNotificationEvent(
        PaymentNotificationEventType eventType,
        String paymentId,
        String paymentReference,
        String orderId,
        String orderNumber,
        String customerId,
        BigDecimal amount,
        BigDecimal refundedAmount,
        String currency,
        String failureReason,
        String dedupSuffix,
        Instant occurredAt
) {
}
