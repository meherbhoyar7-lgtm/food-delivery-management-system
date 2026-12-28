package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.RefundStatus;
import com.fooddelivery.exception.InvalidRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Persistent payment attempt & lifecycle record stored in the {@code payments} MongoDB collection.
 * Never stores card numbers, CVV, UPI PINs, or gateway secrets.
 */
@Document(collection = "payments")
@CompoundIndex(name = "idx_payments_customer_created", def = "{'customerId': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_payments_order_status", def = "{'orderId': 1, 'status': 1}")
@CompoundIndex(name = "idx_payments_status_created", def = "{'status': 1, 'createdAt': -1}")
@CompoundIndex(name = "idx_payments_created", def = "{'createdAt': -1}")
public class Payment extends BaseDocument {

    public static final String GATEWAY_RAZORPAY = "RAZORPAY";
    private static final int MAX_SAFE_TEXT_LENGTH = 300;

    private static final Map<PaymentLifecycleStatus, Set<PaymentLifecycleStatus>> ALLOWED_TRANSITIONS =
            buildTransitionTable();

    @Indexed(unique = true)
    private String paymentReference;

    @Indexed
    private String orderId;

    private String orderNumber;

    @Indexed
    private String customerId;

    @Indexed(unique = true)
    private String razorpayOrderId;

    @Indexed(unique = true, sparse = true)
    private String razorpayPaymentId;

    @Indexed(sparse = true)
    private String razorpayRefundId;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amount;

    private long amountPaise;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal refundedAmount;

    private long refundedAmountPaise;

    private String currency;

    private PaymentLifecycleStatus status;

    private String paymentMethod;

    private String gatewayName;

    private String gatewayOrderStatus;

    private String gatewayResponseReference;

    private String failureCode;

    private String failureDescription;

    private Instant verifiedAt;

    private List<RefundRecord> refunds = new ArrayList<>();

    @Version
    private Long version;

    protected Payment() {
    }

    private Payment(
            String paymentReference,
            String orderId,
            String orderNumber,
            String customerId,
            String razorpayOrderId,
            BigDecimal amount,
            long amountPaise,
            String currency,
            String gatewayOrderStatus,
            String gatewayResponseReference
    ) {
        this.paymentReference = Objects.requireNonNull(paymentReference, "paymentReference must not be null");
        this.orderId = Objects.requireNonNull(orderId, "orderId must not be null");
        this.orderNumber = Objects.requireNonNull(orderNumber, "orderNumber must not be null");
        this.customerId = Objects.requireNonNull(customerId, "customerId must not be null");
        this.razorpayOrderId = Objects.requireNonNull(razorpayOrderId, "razorpayOrderId must not be null");
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.amountPaise = amountPaise;
        this.refundedAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.refundedAmountPaise = 0L;
        this.currency = Objects.requireNonNull(currency, "currency must not be null").trim().toUpperCase();
        this.status = PaymentLifecycleStatus.CREATED;
        this.gatewayName = GATEWAY_RAZORPAY;
        this.gatewayOrderStatus = gatewayOrderStatus != null ? gatewayOrderStatus.trim() : "created";
        this.gatewayResponseReference = sanitizeText(gatewayResponseReference, 120);
    }

    public static Payment createAttempt(
            String paymentReference,
            String orderId,
            String orderNumber,
            String customerId,
            String razorpayOrderId,
            BigDecimal amount,
            String currency,
            String gatewayOrderStatus,
            String safeReceiptRef
    ) {
        long paise = toPaise(amount);
        return new Payment(
                paymentReference,
                orderId,
                orderNumber,
                customerId,
                razorpayOrderId,
                amount,
                paise,
                currency,
                gatewayOrderStatus,
                safeReceiptRef
        );
    }

    /**
     * Exact base-10 rupee-to-paise conversion using BigDecimal arithmetic (never float/double).
     */
    public static long toPaise(BigDecimal rupeesAmount) {
        if (rupeesAmount == null || rupeesAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Payment or refund amount must be greater than zero.");
        }
        if (rupeesAmount.stripTrailingZeros().scale() > 2) {
            throw new InvalidRequestException("Amount cannot specify sub-paise precision beyond 2 decimal places.");
        }
        try {
            return rupeesAmount.setScale(2, RoundingMode.UNNECESSARY)
                    .movePointRight(2)
                    .longValueExact();
        } catch (ArithmeticException ex) {
            throw new InvalidRequestException("Amount is out of supported currency range.");
        }
    }

    public static BigDecimal fromPaise(long paise) {
        return BigDecimal.valueOf(paise, 2);
    }

    public boolean isOwnedByCustomer(String candidateCustomerId) {
        return customerId != null && customerId.equals(candidateCustomerId);
    }

    public boolean isActiveAttempt() {
        return status == PaymentLifecycleStatus.CREATED || status == PaymentLifecycleStatus.PENDING;
    }

    public boolean isSettledPayment() {
        return status == PaymentLifecycleStatus.CAPTURED
                || status == PaymentLifecycleStatus.REFUND_PENDING
                || status == PaymentLifecycleStatus.PARTIALLY_REFUNDED
                || status == PaymentLifecycleStatus.REFUNDED;
    }

    public boolean isRefundable() {
        return (status == PaymentLifecycleStatus.CAPTURED
                || status == PaymentLifecycleStatus.PARTIALLY_REFUNDED
                || status == PaymentLifecycleStatus.REFUND_PENDING)
                && computeRemainingRefundablePaise() > 0L;
    }

    public boolean isTransitionAllowed(PaymentLifecycleStatus targetStatus) {
        Set<PaymentLifecycleStatus> allowed = ALLOWED_TRANSITIONS.get(this.status);
        return allowed != null && allowed.contains(targetStatus);
    }

    public boolean markAuthorized(
            String razorpayPaymentId,
            String method,
            String gatewayOrderStatus,
            String safeReference
    ) {
        if (isSettledPayment() || status == PaymentLifecycleStatus.FAILED) {
            return false;
        }
        if (status == PaymentLifecycleStatus.AUTHORIZED) {
            return false;
        }
        assertTransitionAllowed(PaymentLifecycleStatus.AUTHORIZED);
        this.status = PaymentLifecycleStatus.AUTHORIZED;
        this.razorpayPaymentId = razorpayPaymentId;
        if (method != null && !method.isBlank()) {
            this.paymentMethod = sanitizeMethod(method);
        }
        if (gatewayOrderStatus != null && !gatewayOrderStatus.isBlank()) {
            this.gatewayOrderStatus = gatewayOrderStatus.trim();
        }
        if (safeReference != null && !safeReference.isBlank()) {
            this.gatewayResponseReference = sanitizeText(safeReference, 120);
        }
        return true;
    }

    public void markCaptured(
            String razorpayPaymentId,
            String method,
            String gatewayOrderStatus,
            String safeReference,
            Instant verifiedAt
    ) {
        if (isSettledPayment()) {
            return;
        }
        assertTransitionAllowed(PaymentLifecycleStatus.CAPTURED);
        this.status = PaymentLifecycleStatus.CAPTURED;
        this.razorpayPaymentId = Objects.requireNonNull(razorpayPaymentId, "razorpayPaymentId must not be null");
        this.paymentMethod = sanitizeMethod(method);
        this.gatewayOrderStatus = gatewayOrderStatus != null && !gatewayOrderStatus.isBlank()
                ? gatewayOrderStatus.trim()
                : "paid";
        if (safeReference != null && !safeReference.isBlank()) {
            this.gatewayResponseReference = sanitizeText(safeReference, 120);
        }
        this.failureCode = null;
        this.failureDescription = null;
        this.verifiedAt = Objects.requireNonNull(verifiedAt, "verifiedAt must not be null");
    }

    public boolean markFailed(
            String razorpayPaymentId,
            String method,
            String errorCode,
            String errorDescription
    ) {
        if (isSettledPayment() || status == PaymentLifecycleStatus.FAILED) {
            return false;
        }
        assertTransitionAllowed(PaymentLifecycleStatus.FAILED);
        this.status = PaymentLifecycleStatus.FAILED;
        if (razorpayPaymentId != null && !razorpayPaymentId.isBlank() && this.razorpayPaymentId == null) {
            this.razorpayPaymentId = razorpayPaymentId.trim();
        }
        if (method != null && !method.isBlank()) {
            this.paymentMethod = sanitizeMethod(method);
        }
        this.failureCode = sanitizeText(errorCode, 80);
        this.failureDescription = sanitizeText(errorDescription, MAX_SAFE_TEXT_LENGTH);
        return true;
    }

    public void recordRefundInitiated(RefundRecord record) {
        Objects.requireNonNull(record, "refund record must not be null");
        if (this.refunds == null) {
            this.refunds = new ArrayList<>();
        }
        this.refunds.add(record);
        this.razorpayRefundId = record.getRazorpayRefundId();
        recomputeRefundTotalsAndStatus();
    }

    public void reconcileRefundWebhook(
            String refundId,
            long refundAmountPaise,
            RefundStatus incomingStatus,
            String acquirerRef,
            String failureDesc,
            String fallbackAdminId,
            Instant now
    ) {
        if (this.refunds == null) {
            this.refunds = new ArrayList<>();
        }
        Optional<RefundRecord> match = this.refunds.stream()
                .filter(r -> refundId.equals(r.getRazorpayRefundId()))
                .findFirst();
        if (match.isPresent()) {
            match.get().updateFromWebhook(incomingStatus, acquirerRef, sanitizeText(failureDesc, MAX_SAFE_TEXT_LENGTH), now);
        } else {
            RefundRecord synthetic = RefundRecord.create(
                    "RFD-WH-" + refundId,
                    refundId,
                    null,
                    fromPaise(refundAmountPaise),
                    refundAmountPaise,
                    this.currency,
                    incomingStatus,
                    "Reconciled from Razorpay webhook",
                    fallbackAdminId,
                    acquirerRef,
                    now
            );
            if (incomingStatus == RefundStatus.FAILED) {
                synthetic.updateFromWebhook(RefundStatus.FAILED, acquirerRef, sanitizeText(failureDesc, MAX_SAFE_TEXT_LENGTH), now);
            }
            this.refunds.add(synthetic);
        }
        this.razorpayRefundId = refundId;
        recomputeRefundTotalsAndStatus();
    }

    public long computeConfirmedRefundPaise() {
        if (refunds == null || refunds.isEmpty()) {
            return 0L;
        }
        long sum = 0L;
        for (RefundRecord r : refunds) {
            if (r.getStatus() == RefundStatus.PROCESSED) {
                sum = Math.addExact(sum, r.getAmountPaise());
            }
        }
        return sum;
    }

    public long computeCommittedRefundPaise() {
        if (refunds == null || refunds.isEmpty()) {
            return 0L;
        }
        long sum = 0L;
        for (RefundRecord r : refunds) {
            if (r.getStatus() == RefundStatus.PENDING || r.getStatus() == RefundStatus.PROCESSED) {
                sum = Math.addExact(sum, r.getAmountPaise());
            }
        }
        return sum;
    }

    public long computeRemainingRefundablePaise() {
        return Math.max(0L, this.amountPaise - computeCommittedRefundPaise());
    }

    public Optional<RefundRecord> findRefundByIdempotencyKey(String key) {
        if (key == null || key.isBlank() || refunds == null) {
            return Optional.empty();
        }
        String normalized = key.trim();
        return refunds.stream()
                .filter(r -> normalized.equals(r.getIdempotencyKey()) && r.getStatus() != RefundStatus.FAILED)
                .findFirst();
    }

    private void recomputeRefundTotalsAndStatus() {
        long confirmedPaise = computeConfirmedRefundPaise();
        boolean hasPending = refunds != null && refunds.stream().anyMatch(r -> r.getStatus() == RefundStatus.PENDING);

        this.refundedAmountPaise = confirmedPaise;
        this.refundedAmount = fromPaise(confirmedPaise);

        if (hasPending) {
            this.status = PaymentLifecycleStatus.REFUND_PENDING;
        } else if (confirmedPaise >= this.amountPaise && confirmedPaise > 0L) {
            this.status = PaymentLifecycleStatus.REFUNDED;
        } else if (confirmedPaise > 0L) {
            this.status = PaymentLifecycleStatus.PARTIALLY_REFUNDED;
        } else {
            this.status = PaymentLifecycleStatus.CAPTURED;
        }
    }

    private void assertTransitionAllowed(PaymentLifecycleStatus target) {
        if (!isTransitionAllowed(target)) {
            throw new IllegalStateException("Invalid payment transition from " + status + " to " + target);
        }
    }

    private static String sanitizeMethod(String method) {
        if (method == null || method.isBlank()) {
            return null;
        }
        return method.trim().toLowerCase();
    }

    public static String sanitizeText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String cleaned = value.trim().replaceAll("[\\r\\n]+", " ");
        if (cleaned.length() > maxLength) {
            return cleaned.substring(0, maxLength);
        }
        return cleaned;
    }

    private static Map<PaymentLifecycleStatus, Set<PaymentLifecycleStatus>> buildTransitionTable() {
        Map<PaymentLifecycleStatus, Set<PaymentLifecycleStatus>> table =
                new EnumMap<>(PaymentLifecycleStatus.class);
        table.put(PaymentLifecycleStatus.CREATED, EnumSet.of(
                PaymentLifecycleStatus.PENDING,
                PaymentLifecycleStatus.AUTHORIZED,
                PaymentLifecycleStatus.CAPTURED,
                PaymentLifecycleStatus.FAILED
        ));
        table.put(PaymentLifecycleStatus.PENDING, EnumSet.of(
                PaymentLifecycleStatus.AUTHORIZED,
                PaymentLifecycleStatus.CAPTURED,
                PaymentLifecycleStatus.FAILED
        ));
        table.put(PaymentLifecycleStatus.AUTHORIZED, EnumSet.of(
                PaymentLifecycleStatus.CAPTURED,
                PaymentLifecycleStatus.FAILED
        ));
        table.put(PaymentLifecycleStatus.CAPTURED, EnumSet.of(
                PaymentLifecycleStatus.REFUND_PENDING,
                PaymentLifecycleStatus.PARTIALLY_REFUNDED,
                PaymentLifecycleStatus.REFUNDED
        ));
        table.put(PaymentLifecycleStatus.REFUND_PENDING, EnumSet.of(
                PaymentLifecycleStatus.CAPTURED,
                PaymentLifecycleStatus.REFUND_PENDING,
                PaymentLifecycleStatus.PARTIALLY_REFUNDED,
                PaymentLifecycleStatus.REFUNDED
        ));
        table.put(PaymentLifecycleStatus.PARTIALLY_REFUNDED, EnumSet.of(
                PaymentLifecycleStatus.REFUND_PENDING,
                PaymentLifecycleStatus.PARTIALLY_REFUNDED,
                PaymentLifecycleStatus.REFUNDED
        ));
        table.put(PaymentLifecycleStatus.REFUNDED, EnumSet.noneOf(PaymentLifecycleStatus.class));
        table.put(PaymentLifecycleStatus.FAILED, EnumSet.noneOf(PaymentLifecycleStatus.class));
        return table;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getRazorpayOrderId() {
        return razorpayOrderId;
    }

    public String getRazorpayPaymentId() {
        return razorpayPaymentId;
    }

    public String getRazorpayRefundId() {
        return razorpayRefundId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public BigDecimal getRefundedAmount() {
        return refundedAmount != null ? refundedAmount : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public long getRefundedAmountPaise() {
        return refundedAmountPaise;
    }

    public String getCurrency() {
        return currency;
    }

    public PaymentLifecycleStatus getStatus() {
        return status;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getGatewayName() {
        return gatewayName;
    }

    public String getGatewayOrderStatus() {
        return gatewayOrderStatus;
    }

    public String getGatewayResponseReference() {
        return gatewayResponseReference;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureDescription() {
        return failureDescription;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public List<RefundRecord> getRefunds() {
        return Collections.unmodifiableList(refunds);
    }

    public Long getVersion() {
        return version;
    }
}
