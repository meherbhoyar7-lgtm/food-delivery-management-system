package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.RefundStatus;
import com.fooddelivery.domain.model.RefundRecord;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Safe public/admin projection of an individual refund transaction.
 */
@Schema(description = "Refund transaction summary")
public record RefundResponse(
        String refundReference,
        String razorpayRefundId,
        BigDecimal amount,
        String currency,
        RefundStatus status,
        String reason,
        String initiatedByAdminId,
        String acquirerReference,
        String failureDescription,
        Instant createdAt,
        Instant processedAt
) {

    public static RefundResponse from(RefundRecord record) {
        return new RefundResponse(
                record.getRefundReference(),
                record.getRazorpayRefundId(),
                record.getAmount(),
                record.getCurrency(),
                record.getStatus(),
                record.getReason(),
                record.getInitiatedByAdminId(),
                record.getAcquirerReference(),
                record.getFailureDescription(),
                record.getCreatedAt(),
                record.getProcessedAt()
        );
    }
}
