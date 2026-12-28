package com.fooddelivery.payment.gateway;

/**
 * Immutable projection of authoritative payment details fetched from Razorpay Payments API.
 */
public record GatewayPaymentDetails(
        String razorpayPaymentId,
        String razorpayOrderId,
        long amountPaise,
        String currency,
        String status,
        String method,
        boolean captured,
        String acquirerReference,
        String errorCode,
        String errorDescription
) {
}
