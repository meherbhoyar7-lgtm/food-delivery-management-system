package com.fooddelivery.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.PaymentStatus;
import com.fooddelivery.domain.enums.RefundStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.domain.model.DeliveryAddress;
import com.fooddelivery.domain.model.FoodItem;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.OrderItem;
import com.fooddelivery.domain.model.Payment;
import com.fooddelivery.domain.model.WebhookEvent;
import com.fooddelivery.dto.request.CreatePaymentOrderRequest;
import com.fooddelivery.dto.request.RefundPaymentRequest;
import com.fooddelivery.dto.request.VerifyPaymentRequest;
import com.fooddelivery.dto.response.CreatePaymentOrderResponse;
import com.fooddelivery.dto.response.PagedResponse;
import com.fooddelivery.dto.response.PaymentResponse;
import com.fooddelivery.dto.response.WebhookAckResponse;
import com.fooddelivery.exception.ForbiddenOperationException;
import com.fooddelivery.exception.InvalidPaymentSignatureException;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.exception.PaymentGatewayException;
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.payment.gateway.GatewayOrderResult;
import com.fooddelivery.payment.gateway.GatewayPaymentDetails;
import com.fooddelivery.payment.gateway.GatewayRefundResult;
import com.fooddelivery.payment.gateway.RazorpayGatewayClient;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.PaymentRepository;
import com.fooddelivery.repository.WebhookEventRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

class PaymentServiceImplTest {

    private PaymentRepository paymentRepository;
    private OrderRepository orderRepository;
    private WebhookEventRepository webhookEventRepository;
    private RazorpayGatewayClient gatewayClient;
    private PaymentServiceImpl paymentService;

    private String customerA;
    private String customerB;
    private String adminId;
    private String orderId;
    private String paymentId;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentRepository.class);
        orderRepository = mock(OrderRepository.class);
        webhookEventRepository = mock(WebhookEventRepository.class);
        gatewayClient = mock(RazorpayGatewayClient.class);

        paymentService = new PaymentServiceImpl(
                paymentRepository, orderRepository, webhookEventRepository, gatewayClient
        );

        customerA = new ObjectId().toHexString();
        customerB = new ObjectId().toHexString();
        adminId = new ObjectId().toHexString();
        orderId = new ObjectId().toHexString();
        paymentId = new ObjectId().toHexString();

        when(gatewayClient.getPublicKeyId()).thenReturn("rzp_test_CraveRoute123");
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) {
                ReflectionTestUtils.setField(p, "id", paymentId);
            }
            return p;
        });
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createRazorpayOrderUsesServerOrderAmountConvertsToPaiseReusesActiveAndEnforcesRules() {
        Order unpaidOrder = placedOrder("499.50", PaymentStatus.PENDING);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(unpaidOrder));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of());
        when(paymentRepository.findByPaymentReference(anyString())).thenReturn(Optional.empty());
        when(gatewayClient.createOrder(anyLong(), anyString(), anyString(), anyString()))
                .thenReturn(new GatewayOrderResult("order_Rzp001", 49950L, "INR", "created", "PAY-TEST"));

        CreatePaymentOrderResponse response = paymentService.createRazorpayOrder(
                customerA, new CreatePaymentOrderRequest(orderId)
        );
        assertThat(response.razorpayOrderId()).isEqualTo("order_Rzp001");
        assertThat(response.amount()).isEqualByComparingTo("499.50");
        assertThat(response.amountPaise()).isEqualTo(49950L);
        assertThat(response.currency()).isEqualTo("INR");
        assertThat(response.keyId()).isEqualTo("rzp_test_CraveRoute123");
        assertThat(response.status()).isEqualTo(PaymentLifecycleStatus.CREATED);
        assertThat(response.reusedExistingAttempt()).isFalse();

        // Duplicate attempt while CREATED -> reuses existing gateway order instead of calling SDK again
        Payment existingAttempt = attempt("order_Rzp001", "499.50");
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of(existingAttempt));
        CreatePaymentOrderResponse reused = paymentService.createRazorpayOrder(
                customerA, new CreatePaymentOrderRequest(orderId)
        );
        assertThat(reused.reusedExistingAttempt()).isTrue();
        assertThat(reused.razorpayOrderId()).isEqualTo("order_Rzp001");
        verify(gatewayClient, times(1)).createOrder(anyLong(), anyString(), anyString(), anyString());

        // Reject another customer, invalid order ID, cancelled order, paid order, and gateway failure
        assertThatThrownBy(() -> paymentService.createRazorpayOrder(customerB, new CreatePaymentOrderRequest(orderId)))
                .isInstanceOf(ForbiddenOperationException.class);
        assertThatThrownBy(() -> paymentService.createRazorpayOrder(customerA, new CreatePaymentOrderRequest("bad-id")))
                .isInstanceOf(InvalidRequestException.class);

        Order cancelled = placedOrder("250.00", PaymentStatus.PENDING);
        cancelled.applyStatusTransition(OrderStatus.CANCELLED, customerA, Role.CUSTOMER, Instant.now(), "cancel");
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(cancelled));
        assertThatThrownBy(() -> paymentService.createRazorpayOrder(customerA, new CreatePaymentOrderRequest(orderId)))
                .isInstanceOf(ResourceConflictException.class);

        Order alreadyPaid = placedOrder("250.00", PaymentStatus.PAID);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(alreadyPaid));
        assertThatThrownBy(() -> paymentService.createRazorpayOrder(customerA, new CreatePaymentOrderRequest(orderId)))
                .isInstanceOf(ResourceConflictException.class)
                .hasMessageContaining("already been paid");

        // Gateway failure surfaces as PaymentGatewayException
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(unpaidOrder));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of());
        when(gatewayClient.createOrder(anyLong(), anyString(), anyString(), anyString()))
                .thenThrow(new PaymentGatewayException("Gateway unreachable", true));
        assertThatThrownBy(() -> paymentService.createRazorpayOrder(customerA, new CreatePaymentOrderRequest(orderId)))
                .isInstanceOf(PaymentGatewayException.class);
    }

    @Test
    void verifyPaymentValidatesSignatureOwnershipGatewayLookupReplayAndFailureStates() {
        Order order = placedOrder("499.50", PaymentStatus.PENDING);
        Payment payment = attempt("order_Rzp001", "499.50");

        when(paymentRepository.findByRazorpayOrderId("order_Rzp001")).thenReturn(Optional.of(payment));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(paymentRepository.findByRazorpayPaymentId("pay_Rzp001")).thenReturn(Optional.empty());
        when(gatewayClient.verifyPaymentSignature("order_Rzp001", "pay_Rzp001", "valid_sig")).thenReturn(true);
        when(gatewayClient.fetchPayment("pay_Rzp001")).thenReturn(
                new GatewayPaymentDetails("pay_Rzp001", "order_Rzp001", 49950L, "INR",
                        "captured", "upi", true, "RRN123", null, null)
        );

        PaymentResponse verified = paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp001", "pay_Rzp001", "valid_sig")
        );
        assertThat(verified.status()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        assertThat(verified.paymentMethod()).isEqualTo("upi");
        assertThat(verified.verifiedAt()).isNotNull();
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.PLACED);

        // Duplicate identical verify is idempotent and does not re-fetch gateway
        PaymentResponse idempotent = paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp001", "pay_Rzp001", "valid_sig")
        );
        assertThat(idempotent.status()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        verify(gatewayClient, times(1)).fetchPayment("pay_Rzp001");

        // Replay with a different paymentId on already captured payment -> 409 Conflict
        when(gatewayClient.verifyPaymentSignature("order_Rzp001", "pay_DIFFERENT", "other_sig")).thenReturn(true);
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp001", "pay_DIFFERENT", "other_sig")))
                .isInstanceOf(ResourceConflictException.class);

        // Cross-customer verification blocked -> 403
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerB, new VerifyPaymentRequest("order_Rzp001", "pay_Rzp001", "valid_sig")))
                .isInstanceOf(ForbiddenOperationException.class);

        // Invalid signature blocked -> 401
        when(gatewayClient.verifyPaymentSignature("order_Rzp001", "pay_Rzp001", "bad_sig")).thenReturn(false);
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp001", "pay_Rzp001", "bad_sig")))
                .isInstanceOf(InvalidPaymentSignatureException.class);

        // Gateway mismatch checks (wrong orderId, wrong amount, wrong currency, gateway lookup failure)
        Payment freshAttempt = attempt("order_Rzp002", "499.50");
        Order unpaidOrder = placedOrder("499.50", PaymentStatus.PENDING);
        when(paymentRepository.findByRazorpayOrderId("order_Rzp002")).thenReturn(Optional.of(freshAttempt));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(unpaidOrder));
        when(gatewayClient.verifyPaymentSignature("order_Rzp002", "pay_Rzp002", "sig2")).thenReturn(true);

        when(gatewayClient.fetchPayment("pay_Rzp002")).thenReturn(
                new GatewayPaymentDetails("pay_Rzp002", "order_WRONG", 49950L, "INR",
                        "captured", "card", true, null, null, null)
        );
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp002", "pay_Rzp002", "sig2")))
                .isInstanceOf(ResourceConflictException.class);

        when(gatewayClient.fetchPayment("pay_Rzp002")).thenReturn(
                new GatewayPaymentDetails("pay_Rzp002", "order_Rzp002", 100L, "INR",
                        "captured", "card", true, null, null, null)
        );
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp002", "pay_Rzp002", "sig2")))
                .isInstanceOf(ResourceConflictException.class);

        when(gatewayClient.fetchPayment("pay_Rzp002")).thenReturn(
                new GatewayPaymentDetails("pay_Rzp002", "order_Rzp002", 49950L, "USD",
                        "captured", "card", true, null, null, null)
        );
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp002", "pay_Rzp002", "sig2")))
                .isInstanceOf(ResourceConflictException.class);

        when(gatewayClient.fetchPayment("pay_Rzp002")).thenThrow(new PaymentGatewayException("Timeout", true));
        assertThatThrownBy(() -> paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Rzp002", "pay_Rzp002", "sig2")))
                .isInstanceOf(PaymentGatewayException.class);
        assertThat(unpaidOrder.getPaymentStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void webhooksHandlePreCallbackCaptureDuplicatesOutOfOrderFailedAndRefundEvents() {
        Order order = placedOrder("500.00", PaymentStatus.PENDING);
        Payment payment = attempt("order_Wh001", "500.00");

        when(paymentRepository.findByRazorpayOrderId("order_Wh001")).thenReturn(Optional.of(payment));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(gatewayClient.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
        when(webhookEventRepository.findByEventId(anyString())).thenReturn(Optional.empty());

        // Invalid signature rejected immediately
        when(gatewayClient.verifyWebhookSignature("{}", "bad-sig")).thenReturn(false);
        assertThatThrownBy(() -> paymentService.processWebhook("{}", "bad-sig", "evt_bad"))
                .isInstanceOf(InvalidPaymentSignatureException.class);

        // 1. Webhook captured arrives BEFORE frontend verify callback
        String capturedPayload = """
                {
                  "event": "payment.captured",
                  "payload": {
                    "payment": {
                      "entity": {
                        "id": "pay_Wh001",
                        "order_id": "order_Wh001",
                        "amount": 50000,
                        "currency": "INR",
                        "status": "captured",
                        "method": "card"
                      }
                    }
                  }
                }
                """;
        WebhookAckResponse capturedAck = paymentService.processWebhook(capturedPayload, "valid-wh", "evt_cap_1");
        assertThat(capturedAck.processed()).isTrue();
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);

        // Frontend verify arriving later succeeds idempotently!
        when(gatewayClient.verifyPaymentSignature("order_Wh001", "pay_Wh001", "sig")).thenReturn(true);
        PaymentResponse postWebhookVerify = paymentService.verifyPayment(
                customerA, new VerifyPaymentRequest("order_Wh001", "pay_Wh001", "sig")
        );
        assertThat(postWebhookVerify.status()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        verify(gatewayClient, never()).fetchPayment("pay_Wh001");

        // 2. Duplicate delivery -> ignored cleanly
        when(webhookEventRepository.findByEventId("hdr:evt_cap_1")).thenReturn(Optional.of(
                WebhookEvent.processed("hdr:evt_cap_1", "payment.captured", "order_Wh001", "pay_Wh001", null, Instant.now())
        ));
        WebhookAckResponse dupAck = paymentService.processWebhook(capturedPayload, "valid-wh", "evt_cap_1");
        assertThat(dupAck.processed()).isFalse();
        assertThat(dupAck.status()).isEqualTo("DUPLICATE_IGNORED");

        // 3. Out-of-order payment.authorized and stale payment.failed after capture do NOT regress CAPTURED/PAID
        String authPayload = """
                {"event":"payment.authorized","payload":{"payment":{"entity":{"id":"pay_Wh001","order_id":"order_Wh001","amount":50000,"currency":"INR","method":"card"}}}}
                """;
        paymentService.processWebhook(authPayload, "valid-wh", "evt_auth_late");
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.CAPTURED);

        String failedPayload = """
                {"event":"payment.failed","payload":{"payment":{"entity":{"id":"pay_WhOldFail","order_id":"order_Wh001","amount":50000,"currency":"INR","error_code":"BAD_REQUEST_ERROR","error_description":"Bank declined"}}}}
                """;
        paymentService.processWebhook(failedPayload, "valid-wh", "evt_fail_late");
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.CAPTURED);
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);

        // 4. Unexpected event acknowledged safely without mutations
        WebhookAckResponse unknownAck = paymentService.processWebhook(
                "{\"event\":\"order.paid\",\"payload\":{}}", "valid-wh", "evt_unknown"
        );
        assertThat(unknownAck.status()).isEqualTo("IGNORED_UNSUPPORTED_EVENT");
        assertThat(unknownAck.processed()).isFalse();
    }

    @Test
    void partialFullRefundsValidationDuplicatesFailuresAndWebhookReconciliationWorkCorrectly() {
        Order order = placedOrder("500.00", PaymentStatus.PAID);
        Payment payment = attempt("order_Ref001", "500.00");
        payment.markCaptured("pay_Ref001", "upi", "paid", "RRN1", Instant.now());

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(paymentRepository.findByRazorpayPaymentId("pay_Ref001")).thenReturn(Optional.of(payment));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(gatewayClient.verifyWebhookSignature(anyString(), anyString())).thenReturn(true);
        when(webhookEventRepository.findByEventId(anyString())).thenReturn(Optional.empty());

        // Partial refund 200.00 INR (pending at gateway)
        java.util.concurrent.atomic.AtomicInteger refundSeq = new java.util.concurrent.atomic.AtomicInteger(0);
        when(gatewayClient.createRefund(anyString(), anyLong(), anyString(), anyString()))
                .thenAnswer(inv -> {
                    long amt = inv.getArgument(1);
                    return new GatewayRefundResult(
                            "rfnd_" + amt + "_" + refundSeq.incrementAndGet(),
                            "pay_Ref001", amt, "INR", "pending", null, null
                    );
                });

        PaymentResponse afterPartialInit = paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(new BigDecimal("200.00"), "Missing item", "idem-1")
        );
        assertThat(afterPartialInit.status()).isEqualTo(PaymentLifecycleStatus.REFUND_PENDING);

        // Duplicate idempotency key blocked without hitting gateway twice
        assertThatThrownBy(() -> paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(new BigDecimal("200.00"), "Retry", "idem-1")))
                .isInstanceOf(ResourceConflictException.class);
        verify(gatewayClient, times(1)).createRefund(anyString(), anyLong(), anyString(), anyString());

        // Attempting to refund 350.00 when only 300.00 remains uncommitted must fail!
        assertThatThrownBy(() -> paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(new BigDecimal("350.00"), "Too much", null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("exceeds");

        // Zero / sub-paise validation
        assertThatThrownBy(() -> paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(BigDecimal.ZERO, "Invalid", null)))
                .isInstanceOf(InvalidRequestException.class);

        // Webhook refund.processed confirms 200.00 -> Payment PARTIALLY_REFUNDED & Order PARTIALLY_REFUNDED
        String processedWh = """
                {"event":"refund.processed","payload":{"refund":{"entity":{"id":"rfnd_20000_1","payment_id":"pay_Ref001","amount":20000,"status":"processed","acquirer_data":{"arn":"ARN1"}}}}}
                """;
        paymentService.processWebhook(processedWh, "valid", "evt_ref_proc_1");
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.PARTIALLY_REFUNDED);
        assertThat(payment.getRefundedAmount()).isEqualByComparingTo("200.00");
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        assertThat(order.getRefundedAmount()).isEqualByComparingTo("200.00");

        // Second refund for full remaining balance (amount omitted -> 300.00), then refund.failed restores PARTIALLY_REFUNDED!
        PaymentResponse secondInit = paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(null, "Late delivery compensation", "idem-2")
        );
        assertThat(secondInit.refunds()).hasSize(2);
        assertThat(secondInit.refunds().get(1).amount()).isEqualByComparingTo("300.00");

        String failedRefundWh = """
                {"event":"refund.failed","payload":{"refund":{"entity":{"id":"rfnd_30000_2","payment_id":"pay_Ref001","amount":30000,"status":"failed","error_description":"Bank issue"}}}}
                """;
        paymentService.processWebhook(failedRefundWh, "valid", "evt_ref_fail_2");
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.PARTIALLY_REFUNDED);
        assertThat(payment.computeRemainingRefundablePaise()).isEqualTo(30000L);

        // Complete the full remaining refund via follow-up attempt and verify final REFUNDED state
        PaymentResponse thirdInit = paymentService.initiateRefund(
                adminId, paymentId, new RefundPaymentRequest(null, "Complete remainder", "idem-3")
        );
        assertThat(thirdInit.status()).isEqualTo(PaymentLifecycleStatus.REFUND_PENDING);

        String finalProcessedWh = """
                {"event":"refund.processed","payload":{"refund":{"entity":{"id":"rfnd_30000_3","payment_id":"pay_Ref001","amount":30000,"status":"processed","acquirer_data":{"arn":"ARN3"}}}}}
                """;
        paymentService.processWebhook(finalProcessedWh, "valid", "evt_ref_proc_final");
        assertThat(payment.getStatus()).isEqualTo(PaymentLifecycleStatus.REFUNDED);
        assertThat(payment.getRefundedAmount()).isEqualByComparingTo("500.00");
        assertThat(order.getPaymentStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(order.getRefundedAmount()).isEqualByComparingTo("500.00");

        // Retrying failed payment refund rejected
        String failedPayDocId = new ObjectId().toHexString();
        Payment failedPayment = attempt("order_Failed01", "100.00");
        failedPayment.markFailed("pay_Fail01", "card", "ERR", "Declined");
        ReflectionTestUtils.setField(failedPayment, "id", failedPayDocId);
        when(paymentRepository.findById(failedPayDocId)).thenReturn(Optional.of(failedPayment));
        assertThatThrownBy(() -> paymentService.initiateRefund(
                adminId, failedPayDocId, new RefundPaymentRequest(null, "Refund failed", null)))
                .isInstanceOf(ResourceConflictException.class);
    }

    @Test
    void queryApisEnforceOwnershipAndAdminPagination() {
        Order order = placedOrder("300.00", PaymentStatus.PAID);
        Payment payment = attempt("order_Q1", "300.00");

        when(paymentRepository.findById(paymentId)).thenReturn(Optional.of(payment));
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(order));
        when(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)).thenReturn(List.of(payment));
        when(paymentRepository.findPaymentsForAdmin(any(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(payment)));

        assertThat(paymentService.getCustomerPayment(customerA, paymentId).razorpayOrderId()).isEqualTo("order_Q1");
        assertThatThrownBy(() -> paymentService.getCustomerPayment(customerB, paymentId))
                .isInstanceOf(ForbiddenOperationException.class);

        assertThat(paymentService.getCustomerOrderPayments(customerA, orderId)).hasSize(1);
        assertThatThrownBy(() -> paymentService.getCustomerOrderPayments(customerB, orderId))
                .isInstanceOf(ForbiddenOperationException.class);

        PagedResponse<PaymentResponse> adminList = paymentService.getAdminPayments(null, null, null, 0, 10);
        assertThat(adminList.content()).hasSize(1);
        assertThat(paymentService.getAdminPayment(paymentId).id()).isEqualTo(paymentId);
    }

    private Order placedOrder(String grandTotal, PaymentStatus payStatus) {
        FoodItem food = FoodItem.create("r1", "m1", "Biryani", "Desc", "Biryani",
                new BigDecimal(grandTotal), null, false, true, 15);
        ReflectionTestUtils.setField(food, "id", new ObjectId().toHexString());
        Order o = Order.place(
                "CR-20261220-PAY01",
                customerA,
                new ObjectId().toHexString(),
                "Kitchen",
                null,
                List.of(OrderItem.snapshotFrom(food, 1)),
                new BigDecimal(grandTotal),
                BigDecimal.ZERO.setScale(2),
                BigDecimal.ZERO.setScale(2),
                new BigDecimal(grandTotal),
                "INR",
                DeliveryAddress.snapshot("Buyer", "+91 9876543210", "Line 1", "", "Bandra West",
                        "Mumbai", "Maharashtra", "400050", "India"),
                "",
                Instant.now()
        );
        ReflectionTestUtils.setField(o, "id", orderId);
        if (payStatus != PaymentStatus.PENDING) {
            ReflectionTestUtils.setField(o, "paymentStatus", payStatus);
        }
        return o;
    }

    private Payment attempt(String rzpOrderId, String amount) {
        Payment p = Payment.createAttempt(
                "PAY-20261220-001", orderId, "CR-20261220-PAY01", customerA,
                rzpOrderId, new BigDecimal(amount), "INR", "created", "PAY-20261220-001"
        );
        ReflectionTestUtils.setField(p, "id", paymentId);
        return p;
    }
}
