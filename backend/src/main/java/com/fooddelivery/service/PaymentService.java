package com.fooddelivery.service;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.dto.request.CreatePaymentOrderRequest;
import com.fooddelivery.dto.request.RefundPaymentRequest;
import com.fooddelivery.dto.request.VerifyPaymentRequest;
import com.fooddelivery.dto.response.CreatePaymentOrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.dto.response.WebhookAckResponse;
import java.util.List;
import java.util.Optional;

/**
 * Service contract governing Razorpay payment creation, cryptographic verification,
 * idempotent webhook reconciliation, role-isolated retrieval, and administrative refunds.
 */
public interface PaymentService {

    CreatePaymentOrderResponse createRazorpayOrder(String customerId, CreatePaymentOrderRequest request);

    PaymentResponse verifyPayment(String customerId, VerifyPaymentRequest request);

    WebhookAckResponse processWebhook(String rawPayload, String signatureHeader, String eventIdHeader);

    PaymentResponse getCustomerPayment(String customerId, String paymentId);

    List<PaymentResponse> getCustomerOrderPayments(String customerId, String orderId);

    List<PaymentResponse> getAdminOrderPayments(String orderId);

    PagedResponse<PaymentResponse> getAdminPayments(
            PaymentLifecycleStatus status,
            String orderId,
            String customerId,
            int page,
            int size
    );

    PaymentResponse getAdminPayment(String paymentId);

    PaymentResponse initiateRefund(String adminUserId, String paymentId, RefundPaymentRequest request);

    Optional<PaymentResponse> initiateOrderRejectionRefund(String actorUserId, String orderId, String rejectionReason);
}
