package com.fooddelivery.domain.model;

import com.fooddelivery.domain.enums.RefundStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Embedded refund attempt/settlement history entry stored inside {@link Payment}.
 */
public class RefundRecord {

    private String refundReference;

    private String razorpayRefundId;

    private String idempotencyKey;

    @Field(targetType = FieldType.DECIMAL128)
    private BigDecimal amount;

    private long amountPaise;

    private String currency;

    private RefundStatus status;

    private String reason;

    private String initiatedByAdminId;

    private String acquirerReference;

    private String failureDescription;

    private Instant createdAt;

    private Instant processedAt;

    protected RefundRecord() {
    }

    private RefundRecord(
            String refundReference,
            String razorpayRefundId,
            String idempotencyKey,
            BigDecimal amount,
            long amountPaise,
            String currency,
            RefundStatus status,
            String reason,
            String initiatedByAdminId,
            String acquirerReference,
            String failureDescription,
            Instant createdAt,
            Instant processedAt
    ) {
        this.refundReference = Objects.requireNonNull(refundReference, "refundReference must not be null");
        this.razorpayRefundId = Objects.requireNonNull(razorpayRefundId, "razorpayRefundId must not be null");
        this.idempotencyKey = (idempotencyKey != null && !idempotencyKey.isBlank()) ? idempotencyKey.trim() : null;
        this.amount = Objects.requireNonNull(amount, "amount must not be null");
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("amountPaise must be positive");
        }
        this.amountPaise = amountPaise;
        this.currency = Objects.requireNonNull(currency, "currency must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.reason = reason != null ? reason.trim() : "";
        this.initiatedByAdminId = initiatedByAdminId;
        this.acquirerReference = acquirerReference;
        this.failureDescription = failureDescription;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.processedAt = processedAt;
    }

    public static RefundRecord create(
            String refundReference,
            String razorpayRefundId,
            String idempotencyKey,
            BigDecimal amount,
            long amountPaise,
            String currency,
            RefundStatus status,
            String reason,
            String initiatedByAdminId,
            String acquirerReference,
            Instant now
    ) {
        Instant processedAt = status == RefundStatus.PROCESSED ? now : null;
        return new RefundRecord(
                refundReference,
                razorpayRefundId,
                idempotencyKey,
                amount,
                amountPaise,
                currency,
                status,
                reason,
                initiatedByAdminId,
                acquirerReference,
                null,
                now,
                processedAt
        );
    }

    public void updateFromWebhook(
            RefundStatus incomingStatus,
            String acquirerReference,
            String sanitizedFailureDescription,
            Instant now
    ) {
        // Never downgrade a refund that is already PROCESSED or FAILED
        if (this.status == RefundStatus.PROCESSED || this.status == RefundStatus.FAILED) {
            if (acquirerReference != null && !acquirerReference.isBlank()) {
                this.acquirerReference = acquirerReference.trim();
            }
            return;
        }
        this.status = Objects.requireNonNull(incomingStatus, "incomingStatus must not be null");
        if (acquirerReference != null && !acquirerReference.isBlank()) {
            this.acquirerReference = acquirerReference.trim();
        }
        if (incomingStatus == RefundStatus.PROCESSED) {
            this.processedAt = now;
            this.failureDescription = null;
        } else if (incomingStatus == RefundStatus.FAILED) {
            this.failureDescription = sanitizedFailureDescription;
        }
    }

    public String getRefundReference() {
        return refundReference;
    }

    public String getRazorpayRefundId() {
        return razorpayRefundId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public String getCurrency() {
        return currency;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public String getInitiatedByAdminId() {
        return initiatedByAdminId;
    }

    public String getAcquirerReference() {
        return acquirerReference;
    }

    public String getFailureDescription() {
        return failureDescription;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }
}
