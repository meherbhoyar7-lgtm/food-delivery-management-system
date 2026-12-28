package com.fooddelivery.payment.gateway;

/**
 * Immutable projection of a Razorpay order created via the Orders API.
 */
public record GatewayOrderResult(
        String razorpayOrderId,
        long amountPaise,
        String currency,
        String status,
        String receipt
) {
}
