package com.fooddelivery.payment.gateway;

/**
 * Isolated gateway boundary encapsulating Razorpay Java SDK operations and cryptographic verification.
 */
public interface RazorpayGatewayClient {

    boolean isAvailable();

    String getPublicKeyId();

    GatewayOrderResult createOrder(long amountPaise, String currency, String receipt, String internalOrderId);

    GatewayPaymentDetails fetchPayment(String razorpayPaymentId);

    GatewayRefundResult createRefund(
            String razorpayPaymentId,
            long amountPaise,
            String reason,
            String refundReference
    );

    boolean verifyPaymentSignature(String razorpayOrderId, String razorpayPaymentId, String signature);

    boolean verifyWebhookSignature(String rawPayload, String signature);
}
