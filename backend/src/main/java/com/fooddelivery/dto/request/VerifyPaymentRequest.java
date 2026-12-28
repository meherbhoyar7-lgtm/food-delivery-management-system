package com.fooddelivery.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Callback verification payload sent after Razorpay Checkout finishes on the client.
 * Verification succeeds only after HMAC signature and server-side Razorpay payment lookup checks pass.
 */
@Schema(description = "Razorpay payment callback verification request")
public record VerifyPaymentRequest(
        @Schema(description = "Razorpay order ID returned during payment creation", example = "order_PQrSt123456789")
        @NotBlank(message = "Razorpay order ID is required")
        String razorpayOrderId,

        @Schema(description = "Razorpay payment ID returned by Checkout", example = "pay_XYzAb987654321")
        @NotBlank(message = "Razorpay payment ID is required")
        String razorpayPaymentId,

        @Schema(description = "HMAC-SHA256 signature returned by Razorpay Checkout", example = "9c4a...f1e2")
        @NotBlank(message = "Razorpay signature is required")
        String razorpaySignature
) {
}
