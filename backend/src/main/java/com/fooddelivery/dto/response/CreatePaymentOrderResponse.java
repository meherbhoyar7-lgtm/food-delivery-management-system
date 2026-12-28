package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Frontend-safe payment order initialization response. Never includes key secret or webhook secret.
 */
@Schema(description = "Razorpay order creation response for Checkout initialization")
public record CreatePaymentOrderResponse(
        String paymentId,
        String paymentReference,
        String orderId,
        String orderNumber,
        String razorpayOrderId,
        BigDecimal amount,
        long amountPaise,
        String currency,
        @Schema(description = "Public Razorpay Key ID (safe to pass to Checkout; secret is never exposed)")
        String keyId,
        PaymentLifecycleStatus status,
        String gatewayName,
        boolean reusedExistingAttempt
) {
}
