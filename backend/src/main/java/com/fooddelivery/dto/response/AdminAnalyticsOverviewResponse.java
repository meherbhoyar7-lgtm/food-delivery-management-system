package com.fooddelivery.dto.response;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Aggregated platform metrics distinguishing directory counts, gross order value,
 * verified payment receipts, confirmed refunds, net revenue, and delivery performance.
 */
@Schema(description = "Platform-wide administrative analytics overview")
public record AdminAnalyticsOverviewResponse(
        Instant from,
        Instant to,
        long totalUsers,
        long activeUsers,
        Map<Role, Long> usersByRole,
        long totalRestaurants,
        long activeRestaurants,
        long suspendedRestaurants,
        long totalDeliveryPartners,
        long activeDeliveryPartners,
        long availableDeliveryPartners,
        long totalOrders,
        Map<OrderStatus, Long> ordersByStatus,
        BigDecimal grossOrderValue,
        BigDecimal deliveredOrderValue,
        RevenueSummary revenue,
        PaymentSummary payments,
        DeliverySummary deliveries
) {

    @Schema(description = "Verified payment revenue breakdown (excludes CREATED/PENDING/AUTHORIZED/FAILED attempts)")
    public record RevenueSummary(
            String currency,
            BigDecimal grossOrderValue,
            BigDecimal verifiedSuccessfulPaymentsAmount,
            BigDecimal confirmedRefundsAmount,
            BigDecimal netRevenue
    ) {
    }

    @Schema(description = "Payment success, pending/authorized, failure, and refund statistics")
    public record PaymentSummary(
            long totalAttempts,
            long successfulPaymentsCount,
            long failedPaymentsCount,
            long pendingOrAuthorizedCount,
            long refundPendingCount,
            long confirmedRefundsCount,
            BigDecimal failedPaymentsAmount,
            BigDecimal failureRatePercent
    ) {
    }

    @Schema(description = "Delivery assignment completion breakdown")
    public record DeliverySummary(
            long totalAssignments,
            long activeAssignments,
            long deliveredAssignments,
            long rejectedAssignments,
            long cancelledOrExpiredAssignments,
            BigDecimal completionRatePercent,
            Map<DeliveryAssignmentStatus, Long> assignmentsByStatus
    ) {
    }
}
