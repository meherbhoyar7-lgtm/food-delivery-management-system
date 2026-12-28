package com.fooddelivery.payment.gateway;

/**
 * Immutable projection of a Razorpay refund created via the Refunds API.
 */
public record GatewayRefundResult(
        String razorpayRefundId,
        String razorpayPaymentId,
        long amountPaise,
        String currency,
        String status,
        String acquirerReference,
        String errorDescription
) {
}
