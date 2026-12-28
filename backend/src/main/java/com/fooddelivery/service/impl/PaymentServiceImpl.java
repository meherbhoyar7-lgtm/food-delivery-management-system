package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.AdminAuditActionType;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.PaymentNotificationEventType;
import com.fooddelivery.domain.enums.RefundStatus;
import com.fooddelivery.event.PaymentLifecycleNotificationEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.fooddelivery.domain.model.Order;
import com.fooddelivery.domain.model.Payment;
import com.fooddelivery.domain.model.RefundRecord;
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
import com.fooddelivery.exception.ResourceConflictException;
import com.fooddelivery.exception.ResourceNotFoundException;
import com.fooddelivery.payment.gateway.GatewayOrderResult;
import com.fooddelivery.payment.gateway.GatewayPaymentDetails;
import com.fooddelivery.payment.gateway.GatewayRefundResult;
import com.fooddelivery.payment.gateway.RazorpayGatewayClient;
import com.fooddelivery.repository.OrderRepository;
import com.fooddelivery.repository.PaymentRepository;
import com.fooddelivery.repository.WebhookEventRepository;
import com.fooddelivery.service.AdminAuditService;
import com.fooddelivery.service.PaymentService;
import com.fooddelivery.util.ObjectIdValidator;
import com.fooddelivery.util.PaginationValidator;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Coordinates Razorpay payment creation, signature and gateway verification,
 * webhook event deduplication, order synchronization, and administrative refunds.
 */
@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private static final String REF_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int OPTIMISTIC_RETRY_LIMIT = 3;

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final RazorpayGatewayClient gatewayClient;
    private final ObjectProvider<AdminAuditService> auditServiceProvider;
    private final ObjectProvider<ApplicationEventPublisher> eventPublisherProvider;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            WebhookEventRepository webhookEventRepository,
            RazorpayGatewayClient gatewayClient
    ) {
        this(paymentRepository, orderRepository, webhookEventRepository, gatewayClient, null, null);
    }

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            WebhookEventRepository webhookEventRepository,
            RazorpayGatewayClient gatewayClient,
            ObjectProvider<AdminAuditService> auditServiceProvider
    ) {
        this(paymentRepository, orderRepository, webhookEventRepository, gatewayClient, auditServiceProvider, null);
    }

    @Autowired
    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            WebhookEventRepository webhookEventRepository,
            RazorpayGatewayClient gatewayClient,
            ObjectProvider<AdminAuditService> auditServiceProvider,
            ObjectProvider<ApplicationEventPublisher> eventPublisherProvider
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.gatewayClient = gatewayClient;
        this.auditServiceProvider = auditServiceProvider;
        this.eventPublisherProvider = eventPublisherProvider;
    }

    @Override
    public CreatePaymentOrderResponse createRazorpayOrder(String customerId, CreatePaymentOrderRequest request) {
        ObjectIdValidator.validate(request.orderId(), "order");

        Order order = orderRepository.findById(request.orderId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (!order.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to pay for this order.");
        }
        if (order.isPaidOrRefunded()) {
            throw new ResourceConflictException("Order has already been paid.");
        }
        if (!order.isEligibleForPayment()) {
            throw new ResourceConflictException(
                    "Order cannot be paid in its current status (" + order.getOrderStatus() + ")."
            );
        }

        long authoritativePaise = Payment.toPaise(order.getGrandTotal());
        String currency = order.getCurrency().trim().toUpperCase(Locale.ROOT);
        List<Payment> existingAttempts = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());

        Optional<CreatePaymentOrderResponse> reusable = evaluateExistingAttempts(existingAttempts, authoritativePaise, currency);
        if (reusable.isPresent()) {
            return reusable.get();
        }

        String paymentReference = generateUniquePaymentReference();
        GatewayOrderResult gatewayOrder = gatewayClient.createOrder(
                authoritativePaise, currency, paymentReference, order.getId()
        );

        Payment attempt = Payment.createAttempt(
                paymentReference,
                order.getId(),
                order.getOrderNumber(),
                customerId,
                gatewayOrder.razorpayOrderId(),
                order.getGrandTotal(),
                currency,
                gatewayOrder.status(),
                gatewayOrder.receipt()
        );

        Payment saved;
        try {
            saved = paymentRepository.save(attempt);
        } catch (DuplicateKeyException ex) {
            throw new ResourceConflictException(
                    "A concurrent payment attempt already exists for this order. Please refresh and retry."
            );
        }

        log.info("Created Razorpay payment order paymentRef={} orderId={} razorpayOrderId={} amountPaise={}",
                saved.getPaymentReference(), order.getId(), saved.getRazorpayOrderId(), saved.getAmountPaise());

        return new CreatePaymentOrderResponse(
                saved.getId(),
                saved.getPaymentReference(),
                saved.getOrderId(),
                saved.getOrderNumber(),
                saved.getRazorpayOrderId(),
                saved.getAmount(),
                saved.getAmountPaise(),
                saved.getCurrency(),
                gatewayClient.getPublicKeyId(),
                saved.getStatus(),
                saved.getGatewayName(),
                false
        );
    }

    @Override
    public PaymentResponse verifyPayment(String customerId, VerifyPaymentRequest request) {
        String rzpOrderId = request.razorpayOrderId().trim();
        String rzpPaymentId = request.razorpayPaymentId().trim();
        String rzpSignature = request.razorpaySignature().trim();

        Payment payment = paymentRepository.findByRazorpayOrderId(rzpOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found."));

        if (!payment.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to verify this payment.");
        }

        if (!gatewayClient.verifyPaymentSignature(rzpOrderId, rzpPaymentId, rzpSignature)) {
            throw new InvalidPaymentSignatureException("Razorpay payment signature verification failed.");
        }

        Order order = orderRepository.findById(payment.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated order was not found."));
        if (!order.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to verify payment for this order.");
        }

        if (payment.getStatus() == PaymentLifecycleStatus.FAILED) {
            throw new ResourceConflictException(
                    "This payment attempt has already failed. Please create a new payment order."
            );
        }

        if (payment.isSettledPayment()) {
            if (rzpPaymentId.equals(payment.getRazorpayPaymentId())) {
                synchronizeOrderCaptureIfNeeded(order, payment);
                return PaymentResponse.from(payment);
            }
            throw new ResourceConflictException(
                    "This order payment is already settled under a different transaction reference."
            );
        }

        paymentRepository.findByRazorpayPaymentId(rzpPaymentId).ifPresent(existingWithSameGatewayPay -> {
            if (!existingWithSameGatewayPay.getId().equals(payment.getId())) {
                throw new ResourceConflictException("Razorpay payment ID is already associated with another payment.");
            }
        });

        GatewayPaymentDetails details = gatewayClient.fetchPayment(rzpPaymentId);
        validateGatewayDetailsMatchPayment(details, payment, order);

        Instant now = Instant.now();
        String gatewayStatus = details.status() != null ? details.status().trim().toLowerCase(Locale.ROOT) : "";

        if ("captured".equals(gatewayStatus) || details.captured()) {
            if (order.isPaidOrRefunded() && !payment.getId().equals(order.getActivePaymentId())) {
                throw new ResourceConflictException("Order has already been paid by another payment transaction.");
            }
            Payment updatedPayment = applyCaptureIdempotently(
                    payment.getRazorpayOrderId(),
                    rzpPaymentId,
                    details.method(),
                    "paid",
                    details.acquirerReference(),
                    now
            );
            synchronizeOrderCaptureIfNeeded(orderRepository.findById(order.getId()).orElse(order), updatedPayment);
            publishPaymentEvent(
                    PaymentNotificationEventType.PAYMENT_CAPTURED,
                    updatedPayment,
                    null,
                    "verify:" + rzpPaymentId,
                    now
            );
            log.info("Verified and captured payment paymentRef={} orderId={} razorpayPaymentId={}",
                    updatedPayment.getPaymentReference(), order.getId(), rzpPaymentId);
            return PaymentResponse.from(updatedPayment);
        }

        if ("authorized".equals(gatewayStatus)) {
            payment.markAuthorized(rzpPaymentId, details.method(), "attempted", details.acquirerReference());
            Payment updated = savePaymentResilient(payment);
            return PaymentResponse.from(updated);
        }

        if ("failed".equals(gatewayStatus)) {
            payment.markFailed(rzpPaymentId, details.method(), details.errorCode(), details.errorDescription());
            Payment failedPayment = savePaymentResilient(payment);
            synchronizeOrderFailure(order, failedPayment, now);
            publishPaymentEvent(
                    PaymentNotificationEventType.PAYMENT_FAILED,
                    failedPayment,
                    failedPayment.getFailureDescription(),
                    "verify-fail:" + rzpPaymentId,
                    now
            );
            throw new ResourceConflictException("Payment failed at gateway and could not be verified as paid.");
        }

        throw new ResourceConflictException(
                "Payment is not yet completed at gateway (current gateway status: " + details.status() + ")."
        );
    }

    @Override
    public WebhookAckResponse processWebhook(String rawPayload, String signatureHeader, String eventIdHeader) {
        if (!gatewayClient.verifyWebhookSignature(rawPayload, signatureHeader)) {
            throw new InvalidPaymentSignatureException("Invalid Razorpay webhook signature.");
        }

        JSONObject root = parseWebhookJson(rawPayload);
        String eventType = root.optString("event", "").trim();
        if (eventType.isEmpty()) {
            throw new InvalidRequestException("Webhook payload does not contain an event name.");
        }

        JSONObject payloadObj = root.optJSONObject("payload");
        WebhookIdentifiers ids = extractWebhookIdentifiers(payloadObj);
        String dedupKey = resolveDedupEventId(eventIdHeader, eventType, rawPayload);

        if (webhookEventRepository.findByEventId(dedupKey).isPresent()) {
            log.info("Ignoring duplicate Razorpay webhook eventId={} eventType={}", dedupKey, eventType);
            return new WebhookAckResponse("DUPLICATE_IGNORED", dedupKey, eventType, false);
        }

        Instant now = Instant.now();
        boolean handled = dispatchWebhookEvent(eventType, payloadObj, ids, now);

        try {
            webhookEventRepository.save(WebhookEvent.processed(
                    dedupKey,
                    eventType,
                    ids.razorpayOrderId,
                    ids.razorpayPaymentId,
                    ids.razorpayRefundId,
                    now
            ));
        } catch (DuplicateKeyException ex) {
            return new WebhookAckResponse("DUPLICATE_IGNORED", dedupKey, eventType, false);
        }

        String ackStatus = handled ? "PROCESSED" : "IGNORED_UNSUPPORTED_EVENT";
        log.info("Razorpay webhook acknowledged status={} eventId={} eventType={}", ackStatus, dedupKey, eventType);
        return new WebhookAckResponse(ackStatus, dedupKey, eventType, handled);
    }

    @Override
    public PaymentResponse getCustomerPayment(String customerId, String paymentId) {
        ObjectIdValidator.validate(paymentId, "payment");
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found."));
        if (!payment.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to view this payment.");
        }
        return PaymentResponse.from(payment);
    }

    @Override
    public List<PaymentResponse> getCustomerOrderPayments(String customerId, String orderId) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
        if (!order.isOwnedByCustomer(customerId)) {
            throw new ForbiddenOperationException("You do not have permission to view payments for this order.");
        }
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId()).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Override
    public List<PaymentResponse> getAdminOrderPayments(String orderId) {
        ObjectIdValidator.validate(orderId, "order");
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId.trim()).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Override
    public PagedResponse<PaymentResponse> getAdminPayments(
            PaymentLifecycleStatus status,
            String orderId,
            String customerId,
            int page,
            int size
    ) {
        if (orderId != null && !orderId.isBlank()) {
            ObjectIdValidator.validate(orderId, "order");
        }
        if (customerId != null && !customerId.isBlank()) {
            ObjectIdValidator.validate(customerId, "customer");
        }
        Pageable pageable = PaginationValidator.toPageable(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Payment> payments = paymentRepository.findPaymentsForAdmin(status, orderId, customerId, pageable);
        return PagedResponse.from(payments.map(PaymentResponse::from));
    }

    @Override
    public PaymentResponse getAdminPayment(String paymentId) {
        ObjectIdValidator.validate(paymentId, "payment");
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found."));
        return PaymentResponse.from(payment);
    }

    @Override
    public PaymentResponse initiateRefund(String adminUserId, String paymentId, RefundPaymentRequest request) {
        ObjectIdValidator.validate(paymentId, "payment");
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found."));

        if (payment.getStatus() == PaymentLifecycleStatus.FAILED) {
            throw new ResourceConflictException("Failed payments cannot be refunded.");
        }
        if (!payment.isSettledPayment() || payment.getRazorpayPaymentId() == null) {
            throw new ResourceConflictException("Only captured payments can be refunded.");
        }

        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()
                && payment.findRefundByIdempotencyKey(request.idempotencyKey()).isPresent()) {
            throw new ResourceConflictException("Duplicate refund request detected for this idempotency key.");
        }

        long remainingPaise = payment.computeRemainingRefundablePaise();
        if (remainingPaise <= 0L) {
            throw new ResourceConflictException("Payment has already been fully refunded or has full refund pending.");
        }

        long requestedPaise = request.amount() != null
                ? Payment.toPaise(request.amount())
                : remainingPaise;

        if (requestedPaise > remainingPaise) {
            throw new InvalidRequestException(
                    "Requested refund amount exceeds the remaining refundable balance of INR "
                            + Payment.fromPaise(remainingPaise) + "."
            );
        }

        Order order = orderRepository.findById(payment.getOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Associated order was not found."));

        PaymentResponse refundResponse = executeRefundTransaction(
                adminUserId,
                payment,
                order,
                requestedPaise,
                request.reason().trim(),
                request.idempotencyKey()
        );
        if (auditServiceProvider != null) {
            Map<String, String> meta = new LinkedHashMap<>();
            meta.put("orderId", order.getId());
            meta.put("orderNumber", order.getOrderNumber());
            meta.put("refundStatus", refundResponse.status().name());
            meta.put("refundedAmount", refundResponse.refundedAmount().toPlainString());
            auditServiceProvider.ifAvailable(svc -> svc.recordAction(
                    adminUserId,
                    AdminAuditActionType.PAYMENT_REFUND_INITIATED,
                    "PAYMENT",
                    payment.getId(),
                    true,
                    request.reason().trim(),
                    meta
            ));
        }
        return refundResponse;
    }

    @Override
    public Optional<PaymentResponse> initiateOrderRejectionRefund(
            String actorUserId,
            String orderId,
            String rejectionReason
    ) {
        ObjectIdValidator.validate(orderId, "order");
        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));

        List<Payment> payments = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        Payment settledPayment = payments.stream()
                .filter(p -> p.isSettledPayment() && p.getRazorpayPaymentId() != null)
                .findFirst()
                .orElse(null);

        if (settledPayment == null) {
            return Optional.empty();
        }

        String idempotencyKey = "order-reject-" + order.getId();
        if (settledPayment.findRefundByIdempotencyKey(idempotencyKey).isPresent()) {
            return Optional.of(PaymentResponse.from(settledPayment));
        }

        long remainingPaise = settledPayment.computeRemainingRefundablePaise();
        if (remainingPaise <= 0L) {
            syncOrderRefundSummary(order, settledPayment, Instant.now());
            return Optional.of(PaymentResponse.from(settledPayment));
        }

        String normalizedReason = "Order rejected by restaurant: " + rejectionReason.trim();
        if (normalizedReason.length() > 300) {
            normalizedReason = normalizedReason.substring(0, 300);
        }
        return Optional.of(executeRefundTransaction(
                actorUserId,
                settledPayment,
                order,
                remainingPaise,
                normalizedReason,
                idempotencyKey
        ));
    }

    private PaymentResponse executeRefundTransaction(
            String actorUserId,
            Payment payment,
            Order order,
            long requestedPaise,
            String reason,
            String idempotencyKey
    ) {
        String refundReference = generateUniqueRefundReference();
        GatewayRefundResult gatewayRefund = gatewayClient.createRefund(
                payment.getRazorpayPaymentId(),
                requestedPaise,
                reason,
                refundReference
        );

        RefundStatus mappedStatus = mapGatewayRefundStatus(gatewayRefund.status());
        if (mappedStatus == RefundStatus.FAILED) {
            throw new ResourceConflictException("Razorpay declined the refund request.");
        }

        Instant now = Instant.now();
        BigDecimal requestedAmount = Payment.fromPaise(requestedPaise);
        RefundRecord record = RefundRecord.create(
                refundReference,
                gatewayRefund.razorpayRefundId(),
                idempotencyKey,
                requestedAmount,
                requestedPaise,
                payment.getCurrency(),
                mappedStatus,
                reason,
                actorUserId,
                gatewayRefund.acquirerReference(),
                now
        );

        payment.recordRefundInitiated(record);
        Payment updatedPayment = savePaymentResilient(payment);
        syncOrderRefundSummary(order, updatedPayment, now);

        PaymentNotificationEventType refundEvent = mappedStatus == RefundStatus.PROCESSED
                ? PaymentNotificationEventType.REFUND_PROCESSED
                : PaymentNotificationEventType.REFUND_INITIATED;
        publishPaymentEvent(
                refundEvent,
                updatedPayment,
                reason,
                refundReference,
                now
        );

        log.info("Refund initiated paymentRef={} refundRef={} razorpayRefundId={} amountPaise={} status={}",
                updatedPayment.getPaymentReference(), refundReference,
                gatewayRefund.razorpayRefundId(), requestedPaise, updatedPayment.getStatus());

        return PaymentResponse.from(updatedPayment);
    }

    private Optional<CreatePaymentOrderResponse> evaluateExistingAttempts(
            List<Payment> attempts,
            long authoritativePaise,
            String currency
    ) {
        for (Payment attempt : attempts) {
            if (attempt.isSettledPayment() || attempt.getStatus() == PaymentLifecycleStatus.AUTHORIZED) {
                throw new ResourceConflictException(
                        "An authorized or completed payment already exists for this order."
                );
            }
            if (attempt.isActiveAttempt()) {
                if (attempt.getAmountPaise() == authoritativePaise && currency.equalsIgnoreCase(attempt.getCurrency())) {
                    return Optional.of(new CreatePaymentOrderResponse(
                            attempt.getId(),
                            attempt.getPaymentReference(),
                            attempt.getOrderId(),
                            attempt.getOrderNumber(),
                            attempt.getRazorpayOrderId(),
                            attempt.getAmount(),
                            attempt.getAmountPaise(),
                            attempt.getCurrency(),
                            gatewayClient.getPublicKeyId(),
                            attempt.getStatus(),
                            attempt.getGatewayName(),
                            true
                    ));
                }
                throw new ResourceConflictException("An active payment attempt already exists for this order.");
            }
        }
        return Optional.empty();
    }

    private void validateGatewayDetailsMatchPayment(GatewayPaymentDetails details, Payment payment, Order order) {
        if (details == null || details.razorpayOrderId() == null
                || !payment.getRazorpayOrderId().equals(details.razorpayOrderId())) {
            throw new ResourceConflictException("Gateway payment order ID does not match internal payment record.");
        }
        long expectedOrderPaise = Payment.toPaise(order.getGrandTotal());
        if (details.amountPaise() != payment.getAmountPaise() || details.amountPaise() != expectedOrderPaise) {
            throw new ResourceConflictException("Gateway payment amount does not match expected order total.");
        }
        if (details.currency() == null || !payment.getCurrency().equalsIgnoreCase(details.currency().trim())) {
            throw new ResourceConflictException("Gateway payment currency does not match expected order currency.");
        }
    }

    private boolean dispatchWebhookEvent(
            String eventType,
            JSONObject payloadObj,
            WebhookIdentifiers ids,
            Instant now
    ) {
        return switch (eventType) {
            case "payment.authorized" -> {
                handleWebhookPaymentAuthorized(payloadObj, ids);
                yield true;
            }
            case "payment.captured" -> {
                handleWebhookPaymentCaptured(payloadObj, ids, now);
                yield true;
            }
            case "payment.failed" -> {
                handleWebhookPaymentFailed(payloadObj, ids, now);
                yield true;
            }
            case "refund.created" -> {
                handleWebhookRefund(payloadObj, ids, RefundStatus.PENDING, now);
                yield true;
            }
            case "refund.processed" -> {
                handleWebhookRefund(payloadObj, ids, RefundStatus.PROCESSED, now);
                yield true;
            }
            case "refund.failed" -> {
                handleWebhookRefund(payloadObj, ids, RefundStatus.FAILED, now);
                yield true;
            }
            default -> false;
        };
    }

    private void handleWebhookPaymentAuthorized(JSONObject payloadObj, WebhookIdentifiers ids) {
        JSONObject paymentEntity = extractEntity(payloadObj, "payment");
        if (paymentEntity == null) {
            throw new InvalidRequestException("Webhook payment.authorized payload is missing payment entity.");
        }
        Optional<Payment> maybePayment = locatePayment(ids.razorpayOrderId, ids.razorpayPaymentId);
        if (maybePayment.isEmpty()) {
            log.warn("Webhook payment.authorized ignored because payment record does not exist locally");
            return;
        }
        Payment payment = maybePayment.get();
        validateWebhookAmountAndCurrency(paymentEntity, payment);

        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Payment fresh = attempt == 0 ? payment : locatePayment(ids.razorpayOrderId, ids.razorpayPaymentId).orElse(payment);
            boolean updated = fresh.markAuthorized(
                    ids.razorpayPaymentId,
                    optStr(paymentEntity, "method"),
                    "attempted",
                    extractAcquirerRef(paymentEntity)
            );
            if (!updated) {
                return;
            }
            try {
                paymentRepository.save(fresh);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private void handleWebhookPaymentCaptured(JSONObject payloadObj, WebhookIdentifiers ids, Instant now) {
        JSONObject paymentEntity = extractEntity(payloadObj, "payment");
        if (paymentEntity == null) {
            throw new InvalidRequestException("Webhook payment.captured payload is missing payment entity.");
        }
        Payment payment = locatePayment(ids.razorpayOrderId, ids.razorpayPaymentId)
                .orElse(null);
        if (payment == null) {
            log.warn("Webhook payment.captured ignored because no matching local payment exists");
            return;
        }
        validateWebhookAmountAndCurrency(paymentEntity, payment);
        if (payment.getStatus() == PaymentLifecycleStatus.FAILED) {
            log.warn("Webhook payment.captured ignored for already FAILED payment attempt {}", payment.getPaymentReference());
            return;
        }

        boolean wasAlreadySettled = payment.isSettledPayment();
        Payment captured = applyCaptureIdempotently(
                payment.getRazorpayOrderId(),
                ids.razorpayPaymentId,
                optStr(paymentEntity, "method"),
                "paid",
                extractAcquirerRef(paymentEntity),
                now
        );
        orderRepository.findById(captured.getOrderId())
                .ifPresent(order -> synchronizeOrderCaptureIfNeeded(order, captured));
        if (!wasAlreadySettled) {
            publishPaymentEvent(
                    PaymentNotificationEventType.PAYMENT_CAPTURED,
                    captured,
                    null,
                    "wh:" + ids.razorpayPaymentId,
                    now
            );
        }
    }

    private void handleWebhookPaymentFailed(JSONObject payloadObj, WebhookIdentifiers ids, Instant now) {
        JSONObject paymentEntity = extractEntity(payloadObj, "payment");
        if (paymentEntity == null) {
            throw new InvalidRequestException("Webhook payment.failed payload is missing payment entity.");
        }
        Optional<Payment> maybePayment = locatePayment(ids.razorpayOrderId, ids.razorpayPaymentId);
        if (maybePayment.isEmpty()) {
            return;
        }
        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Payment fresh = attempt == 0 ? maybePayment.get()
                    : locatePayment(ids.razorpayOrderId, ids.razorpayPaymentId).orElse(maybePayment.get());
            boolean transitioned = fresh.markFailed(
                    ids.razorpayPaymentId,
                    optStr(paymentEntity, "method"),
                    optStr(paymentEntity, "error_code"),
                    optStr(paymentEntity, "error_description")
            );
            if (!transitioned) {
                return;
            }
            try {
                Payment saved = paymentRepository.save(fresh);
                orderRepository.findById(saved.getOrderId())
                        .ifPresent(order -> synchronizeOrderFailure(order, saved, now));
                publishPaymentEvent(
                        PaymentNotificationEventType.PAYMENT_FAILED,
                        saved,
                        saved.getFailureDescription(),
                        "wh-fail:" + ids.razorpayPaymentId,
                        now
                );
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private void handleWebhookRefund(
            JSONObject payloadObj,
            WebhookIdentifiers ids,
            RefundStatus fallbackTargetStatus,
            Instant now
    ) {
        JSONObject refundEntity = extractEntity(payloadObj, "refund");
        if (refundEntity == null) {
            throw new InvalidRequestException("Webhook refund event payload is missing refund entity.");
        }
        String refundId = optStr(refundEntity, "id");
        String paymentId = optStr(refundEntity, "payment_id");
        long refundAmountPaise = refundEntity.optLong("amount", 0L);
        if (refundId == null || paymentId == null || refundAmountPaise <= 0L) {
            throw new InvalidRequestException("Webhook refund entity is missing required fields.");
        }

        Optional<Payment> maybePayment = paymentRepository.findByRazorpayPaymentId(paymentId)
                .or(() -> paymentRepository.findByRefundsRazorpayRefundId(refundId));
        if (maybePayment.isEmpty()) {
            log.warn("Webhook refund event ignored because no local payment exists for gateway paymentId");
            return;
        }

        String rawStatus = optStr(refundEntity, "status");
        RefundStatus effectiveStatus = rawStatus != null ? mapGatewayRefundStatus(rawStatus) : fallbackTargetStatus;
        if (fallbackTargetStatus == RefundStatus.PROCESSED) {
            effectiveStatus = RefundStatus.PROCESSED;
        } else if (fallbackTargetStatus == RefundStatus.FAILED) {
            effectiveStatus = RefundStatus.FAILED;
        }

        String acquirerRef = extractAcquirerRef(refundEntity);
        String failureDesc = optStr(refundEntity, "error_description");

        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Payment fresh = attempt == 0 ? maybePayment.get()
                    : paymentRepository.findById(maybePayment.get().getId()).orElse(maybePayment.get());
            if (!fresh.isSettledPayment()) {
                return;
            }
            fresh.reconcileRefundWebhook(
                    refundId,
                    refundAmountPaise,
                    effectiveStatus,
                    acquirerRef,
                    failureDesc,
                    "WEBHOOK",
                    now
            );
            try {
                Payment saved = paymentRepository.save(fresh);
                orderRepository.findById(saved.getOrderId())
                        .ifPresent(order -> syncOrderRefundSummary(order, saved, now));
                if (effectiveStatus == RefundStatus.PROCESSED) {
                    publishPaymentEvent(
                            PaymentNotificationEventType.REFUND_PROCESSED,
                            saved,
                            null,
                            "wh-ref:" + refundId,
                            now
                    );
                } else if (effectiveStatus == RefundStatus.FAILED) {
                    publishPaymentEvent(
                            PaymentNotificationEventType.REFUND_FAILED,
                            saved,
                            failureDesc,
                            "wh-ref-fail:" + refundId,
                            now
                    );
                }
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private Payment applyCaptureIdempotently(
            String razorpayOrderId,
            String razorpayPaymentId,
            String method,
            String gatewayOrderStatus,
            String acquirerRef,
            Instant now
    ) {
        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Payment current = paymentRepository.findByRazorpayOrderId(razorpayOrderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Payment record not found."));
            if (current.isSettledPayment()) {
                return current;
            }
            current.markCaptured(razorpayPaymentId, method, gatewayOrderStatus, acquirerRef, now);
            try {
                return paymentRepository.save(current);
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
        return paymentRepository.findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found."));
    }

    private void synchronizeOrderCaptureIfNeeded(Order order, Payment payment) {
        if (order == null || !payment.isSettledPayment()) {
            return;
        }
        Instant verifiedAt = payment.getVerifiedAt() != null ? payment.getVerifiedAt() : Instant.now();
        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Order current = attempt == 0 ? order : orderRepository.findById(order.getId()).orElse(order);
            if (current.isPaidOrRefunded() && payment.getId().equals(current.getActivePaymentId())) {
                return;
            }
            current.recordPaymentCapture(payment.getId(), payment.getRazorpayPaymentId(), verifiedAt);
            try {
                orderRepository.save(current);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private void synchronizeOrderFailure(Order order, Payment failedPayment, Instant now) {
        if (order == null || order.isPaidOrRefunded()) {
            return;
        }
        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Order current = attempt == 0 ? order : orderRepository.findById(order.getId()).orElse(order);
            if (current.isPaidOrRefunded()) {
                return;
            }
            current.recordPaymentFailure(failedPayment.getId(), now);
            try {
                orderRepository.save(current);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private void syncOrderRefundSummary(Order order, Payment payment, Instant now) {
        if (order == null) {
            return;
        }
        for (int attempt = 0; attempt < OPTIMISTIC_RETRY_LIMIT; attempt++) {
            Order current = attempt == 0 ? order : orderRepository.findById(order.getId()).orElse(order);
            current.recordRefundSummary(payment.getRefundedAmount(), now);
            try {
                orderRepository.save(current);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt == OPTIMISTIC_RETRY_LIMIT - 1) {
                    throw ex;
                }
            }
        }
    }

    private Payment savePaymentResilient(Payment payment) {
        try {
            return paymentRepository.save(payment);
        } catch (DuplicateKeyException ex) {
            throw new ResourceConflictException("Conflicting Razorpay payment reference detected.");
        }
    }

    private Optional<Payment> locatePayment(String razorpayOrderId, String razorpayPaymentId) {
        if (razorpayOrderId != null && !razorpayOrderId.isBlank()) {
            Optional<Payment> byOrder = paymentRepository.findByRazorpayOrderId(razorpayOrderId);
            if (byOrder.isPresent()) {
                return byOrder;
            }
        }
        if (razorpayPaymentId != null && !razorpayPaymentId.isBlank()) {
            return paymentRepository.findByRazorpayPaymentId(razorpayPaymentId);
        }
        return Optional.empty();
    }

    private static void validateWebhookAmountAndCurrency(JSONObject paymentEntity, Payment payment) {
        long webhookAmount = paymentEntity.optLong("amount", -1L);
        String webhookCurrency = optStr(paymentEntity, "currency");
        if (webhookAmount > 0 && webhookAmount != payment.getAmountPaise()) {
            throw new ResourceConflictException("Webhook payment amount mismatch.");
        }
        if (webhookCurrency != null && !payment.getCurrency().equalsIgnoreCase(webhookCurrency)) {
            throw new ResourceConflictException("Webhook payment currency mismatch.");
        }
    }

    private static RefundStatus mapGatewayRefundStatus(String gatewayStatus) {
        if (gatewayStatus == null) {
            return RefundStatus.PENDING;
        }
        return switch (gatewayStatus.trim().toLowerCase(Locale.ROOT)) {
            case "processed" -> RefundStatus.PROCESSED;
            case "failed" -> RefundStatus.FAILED;
            default -> RefundStatus.PENDING;
        };
    }

    private static JSONObject parseWebhookJson(String rawPayload) {
        try {
            return new JSONObject(rawPayload);
        } catch (JSONException ex) {
            throw new InvalidRequestException("Malformed webhook JSON payload.");
        }
    }

    private static JSONObject extractEntity(JSONObject payloadObj, String entityKey) {
        if (payloadObj == null) {
            return null;
        }
        JSONObject wrapper = payloadObj.optJSONObject(entityKey);
        return wrapper != null ? wrapper.optJSONObject("entity") : null;
    }

    private static WebhookIdentifiers extractWebhookIdentifiers(JSONObject payloadObj) {
        JSONObject paymentEntity = extractEntity(payloadObj, "payment");
        JSONObject refundEntity = extractEntity(payloadObj, "refund");
        String rzpOrderId = paymentEntity != null ? optStr(paymentEntity, "order_id") : null;
        String rzpPaymentId = paymentEntity != null ? optStr(paymentEntity, "id") : null;
        String rzpRefundId = refundEntity != null ? optStr(refundEntity, "id") : null;
        if (rzpPaymentId == null && refundEntity != null) {
            rzpPaymentId = optStr(refundEntity, "payment_id");
        }
        return new WebhookIdentifiers(rzpOrderId, rzpPaymentId, rzpRefundId);
    }

    private static String resolveDedupEventId(String headerEventId, String eventType, String rawPayload) {
        if (headerEventId != null && !headerEventId.isBlank()) {
            return "hdr:" + headerEventId.trim();
        }
        return "fb:" + eventType + ":" + sha256Hex(rawPayload);
    }

    private static String sha256Hex(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private static String extractAcquirerRef(JSONObject entity) {
        if (entity == null) {
            return null;
        }
        JSONObject acquirer = entity.optJSONObject("acquirer_data");
        if (acquirer == null) {
            return null;
        }
        for (String key : new String[]{"rrn", "arn", "bank_transaction_id", "upi_transaction_id"}) {
            String value = optStr(acquirer, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String optStr(JSONObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.isNull(key)) {
            return null;
        }
        String raw = String.valueOf(obj.opt(key)).trim();
        return raw.isEmpty() || "null".equalsIgnoreCase(raw) ? null : raw;
    }

    private String generateUniquePaymentReference() {
        String datePart = DATE_FORMAT.format(Instant.now());
        for (int i = 0; i < 5; i++) {
            String candidate = "PAY-" + datePart + "-" + randomCode(6);
            if (paymentRepository.findByPaymentReference(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "PAY-" + datePart + "-" + Long.toUnsignedString(SECURE_RANDOM.nextLong(), 36).toUpperCase();
    }

    private static String generateUniqueRefundReference() {
        String datePart = DATE_FORMAT.format(Instant.now());
        return "RFD-" + datePart + "-" + randomCode(6);
    }

    private static String randomCode(int len) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            sb.append(REF_ALPHABET.charAt(SECURE_RANDOM.nextInt(REF_ALPHABET.length())));
        }
        return sb.toString();
    }

    private void publishPaymentEvent(
            PaymentNotificationEventType eventType,
            Payment payment,
            String failureReason,
            String dedupSuffix,
            Instant occurredAt
    ) {
        if (eventPublisherProvider == null || payment == null) {
            return;
        }
        eventPublisherProvider.ifAvailable(pub -> pub.publishEvent(new PaymentLifecycleNotificationEvent(
                eventType,
                payment.getId(),
                payment.getPaymentReference(),
                payment.getOrderId(),
                payment.getOrderNumber(),
                payment.getCustomerId(),
                payment.getAmount(),
                payment.getRefundedAmount(),
                payment.getCurrency(),
                failureReason,
                dedupSuffix,
                occurredAt
        )));
    }

    private record WebhookIdentifiers(String razorpayOrderId, String razorpayPaymentId, String razorpayRefundId) {
    }
}
