package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.model.Payment;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Sanitized customer/admin view of a Razorpay payment record.
 */
@Schema(description = "Payment status and audit details response")
public record PaymentResponse(
        String id,
        String paymentReference,
        String orderId,
        String orderNumber,
        String customerId,
        String razorpayOrderId,
        String razorpayPaymentId,
        String razorpayRefundId,
        BigDecimal amount,
        long amountPaise,
        BigDecimal refundedAmount,
        String currency,
        PaymentLifecycleStatus status,
        String paymentMethod,
        String gatewayName,
        String gatewayResponseReference,
        String failureCode,
        String failureDescription,
        List<RefundResponse> refunds,
        Instant verifiedAt,
        Instant createdAt,
        Instant updatedAt
) {

    public static PaymentResponse from(Payment payment) {
        List<RefundResponse> refundDtos = payment.getRefunds().stream()
                .map(RefundResponse::from)
                .toList();
        return new PaymentResponse(
                payment.getId(),
                payment.getPaymentReference(),
                payment.getOrderId(),
                payment.getOrderNumber(),
                payment.getCustomerId(),
                payment.getRazorpayOrderId(),
                payment.getRazorpayPaymentId(),
                payment.getRazorpayRefundId(),
                payment.getAmount(),
                payment.getAmountPaise(),
                payment.getRefundedAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getPaymentMethod(),
                payment.getGatewayName(),
                payment.getGatewayResponseReference(),
                payment.getFailureCode(),
                payment.getFailureDescription(),
                refundDtos,
                payment.getVerifiedAt(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }
}
