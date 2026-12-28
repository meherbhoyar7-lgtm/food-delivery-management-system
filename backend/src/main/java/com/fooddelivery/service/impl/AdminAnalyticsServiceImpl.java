package com.fooddelivery.service.impl;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.model.Restaurant;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.DeliverySummary;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.PaymentSummary;
import com.fooddelivery.dto.response.AdminAnalyticsOverviewResponse.RevenueSummary;
import com.fooddelivery.dto.response.OrderTrendPointResponse;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import com.fooddelivery.dto.response.RestaurantPerformanceResponse;
import com.fooddelivery.exception.InvalidRequestException;
import com.fooddelivery.repository.AdminAnalyticsRepository;
import com.fooddelivery.repository.AdminAnalyticsRepository.DailyOrderBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.DailyPaymentBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.DirectoryCountsAggregate;
import com.fooddelivery.repository.AdminAnalyticsRepository.OrderStatusBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.PaymentStatusBucket;
import com.fooddelivery.repository.AdminAnalyticsRepository.RestaurantOrderAggregate;
import com.fooddelivery.repository.RestaurantRepository;
import com.fooddelivery.service.AdminAnalyticsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

/**
 * Computes platform metrics with strict {@link BigDecimal} currency arithmetic,
 * explicitly excluding non-captured/failed payment attempts from realized revenue
 * and returning {@code null} rates when underlying data is insufficient.
 */
@Service
public class AdminAnalyticsServiceImpl implements AdminAnalyticsService {

    private static final String DEFAULT_CURRENCY = "INR";
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 50;

    private static final Set<PaymentLifecycleStatus> VERIFIED_PAYMENT_STATUSES = EnumSet.of(
            PaymentLifecycleStatus.CAPTURED,
            PaymentLifecycleStatus.REFUND_PENDING,
            PaymentLifecycleStatus.PARTIALLY_REFUNDED,
            PaymentLifecycleStatus.REFUNDED
    );

    private static final Set<PaymentLifecycleStatus> CONFIRMED_REFUND_STATUSES = EnumSet.of(
            PaymentLifecycleStatus.PARTIALLY_REFUNDED,
            PaymentLifecycleStatus.REFUNDED
    );

    private static final Set<PaymentLifecycleStatus> PENDING_OR_AUTHORIZED_STATUSES = EnumSet.of(
            PaymentLifecycleStatus.CREATED,
            PaymentLifecycleStatus.PENDING,
            PaymentLifecycleStatus.AUTHORIZED
    );

    private final AdminAnalyticsRepository analyticsRepository;
    private final RestaurantRepository restaurantRepository;

    public AdminAnalyticsServiceImpl(
            AdminAnalyticsRepository analyticsRepository,
            RestaurantRepository restaurantRepository
    ) {
        this.analyticsRepository = analyticsRepository;
        this.restaurantRepository = restaurantRepository;
    }

    @Override
    public AdminAnalyticsOverviewResponse getOverview(Instant from, Instant to) {
        validateDateRange(from, to);

        DirectoryCountsAggregate directory = analyticsRepository.fetchDirectoryCounts();
        List<OrderStatusBucket> orderBuckets = analyticsRepository.aggregateOrdersByStatus(from, to);
        List<PaymentStatusBucket> paymentBuckets = analyticsRepository.aggregatePaymentsByStatus(from, to);
        Map<DeliveryAssignmentStatus, Long> assignmentCounts =
                analyticsRepository.aggregateDeliveryAssignmentsByStatus(from, to);

        Map<OrderStatus, Long> ordersByStatus = new EnumMap<>(OrderStatus.class);
        for (OrderStatus status : OrderStatus.values()) {
            ordersByStatus.put(status, 0L);
        }
        long totalOrders = 0L;
        BigDecimal grossOrderValue = ZERO_AMOUNT;
        BigDecimal deliveredOrderValue = ZERO_AMOUNT;
        for (OrderStatusBucket bucket : orderBuckets) {
            ordersByStatus.put(bucket.status(), bucket.count());
            totalOrders += bucket.count();
            BigDecimal value = safeAmount(bucket.totalGrandTotal());
            grossOrderValue = grossOrderValue.add(value);
            if (bucket.status() == OrderStatus.DELIVERED) {
                deliveredOrderValue = deliveredOrderValue.add(value);
            }
        }
        grossOrderValue = grossOrderValue.setScale(2, RoundingMode.HALF_UP);
        deliveredOrderValue = deliveredOrderValue.setScale(2, RoundingMode.HALF_UP);

        long totalPaymentAttempts = 0L;
        long successfulPaymentsCount = 0L;
        long failedPaymentsCount = 0L;
        long pendingOrAuthorizedCount = 0L;
        long refundPendingCount = 0L;
        long confirmedRefundsCount = 0L;
        BigDecimal verifiedSuccessfulPaymentsAmount = ZERO_AMOUNT;
        BigDecimal confirmedRefundsAmount = ZERO_AMOUNT;
        BigDecimal failedPaymentsAmount = ZERO_AMOUNT;

        for (PaymentStatusBucket bucket : paymentBuckets) {
            totalPaymentAttempts += bucket.count();
            PaymentLifecycleStatus status = bucket.status();
            BigDecimal amount = safeAmount(bucket.totalAmount());
            BigDecimal refunded = safeAmount(bucket.totalRefundedAmount());

            if (VERIFIED_PAYMENT_STATUSES.contains(status)) {
                successfulPaymentsCount += bucket.count();
                verifiedSuccessfulPaymentsAmount = verifiedSuccessfulPaymentsAmount.add(amount);
            } else if (status == PaymentLifecycleStatus.FAILED) {
                failedPaymentsCount += bucket.count();
                failedPaymentsAmount = failedPaymentsAmount.add(amount);
            } else if (PENDING_OR_AUTHORIZED_STATUSES.contains(status)) {
                pendingOrAuthorizedCount += bucket.count();
            }

            if (status == PaymentLifecycleStatus.REFUND_PENDING) {
                refundPendingCount += bucket.count();
            } else if (CONFIRMED_REFUND_STATUSES.contains(status)) {
                confirmedRefundsCount += bucket.count();
                confirmedRefundsAmount = confirmedRefundsAmount.add(refunded);
            }
        }

        verifiedSuccessfulPaymentsAmount = verifiedSuccessfulPaymentsAmount.setScale(2, RoundingMode.HALF_UP);
        confirmedRefundsAmount = confirmedRefundsAmount.setScale(2, RoundingMode.HALF_UP);
        failedPaymentsAmount = failedPaymentsAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal netRevenue = verifiedSuccessfulPaymentsAmount.subtract(confirmedRefundsAmount)
                .setScale(2, RoundingMode.HALF_UP);

        long finalizedPayments = successfulPaymentsCount + failedPaymentsCount;
        BigDecimal paymentFailureRate = finalizedPayments > 0
                ? computePercent(failedPaymentsCount, finalizedPayments)
                : null;

        long activeAssignments = countAssignments(assignmentCounts, DeliveryAssignmentStatus.PENDING_ASSIGNMENT)
                + countAssignments(assignmentCounts, DeliveryAssignmentStatus.ASSIGNED)
                + countAssignments(assignmentCounts, DeliveryAssignmentStatus.ACCEPTED)
                + countAssignments(assignmentCounts, DeliveryAssignmentStatus.PICKED_UP);
        long deliveredAssignments = countAssignments(assignmentCounts, DeliveryAssignmentStatus.DELIVERED);
        long rejectedAssignments = countAssignments(assignmentCounts, DeliveryAssignmentStatus.REJECTED);
        long cancelledOrExpiredAssignments = countAssignments(assignmentCounts, DeliveryAssignmentStatus.CANCELLED)
                + countAssignments(assignmentCounts, DeliveryAssignmentStatus.EXPIRED);
        long totalAssignments = activeAssignments + deliveredAssignments + rejectedAssignments + cancelledOrExpiredAssignments;
        BigDecimal deliveryCompletionRate = totalAssignments > 0
                ? computePercent(deliveredAssignments, totalAssignments)
                : null;

        return new AdminAnalyticsOverviewResponse(
                from,
                to,
                directory.totalUsers(),
                directory.activeUsers(),
                directory.usersByRole(),
                directory.totalRestaurants(),
                directory.activeRestaurants(),
                directory.suspendedRestaurants(),
                directory.totalDeliveryPartners(),
                directory.activeDeliveryPartners(),
                directory.availableDeliveryPartners(),
                totalOrders,
                ordersByStatus,
                grossOrderValue,
                deliveredOrderValue,
                new RevenueSummary(
                        DEFAULT_CURRENCY,
                        grossOrderValue,
                        verifiedSuccessfulPaymentsAmount,
                        confirmedRefundsAmount,
                        netRevenue
                ),
                new PaymentSummary(
                        totalPaymentAttempts,
                        successfulPaymentsCount,
                        failedPaymentsCount,
                        pendingOrAuthorizedCount,
                        refundPendingCount,
                        confirmedRefundsCount,
                        failedPaymentsAmount,
                        paymentFailureRate
                ),
                new DeliverySummary(
                        totalAssignments,
                        activeAssignments,
                        deliveredAssignments,
                        rejectedAssignments,
                        cancelledOrExpiredAssignments,
                        deliveryCompletionRate,
                        assignmentCounts
                )
        );
    }

    @Override
    public List<OrderTrendPointResponse> getOrderTrends(Instant from, Instant to) {
        validateDateRange(from, to);

        List<DailyOrderBucket> orderBuckets = analyticsRepository.aggregateDailyOrders(from, to);
        List<DailyPaymentBucket> paymentBuckets = analyticsRepository.aggregateDailyVerifiedPayments(from, to);

        Map<String, MutableDayAccumulator> byDate = new TreeMap<>();
        for (DailyOrderBucket bucket : orderBuckets) {
            MutableDayAccumulator acc = byDate.computeIfAbsent(bucket.date(), d -> new MutableDayAccumulator());
            acc.orderCount += bucket.count();
            if (bucket.status() == OrderStatus.DELIVERED) {
                acc.deliveredCount += bucket.count();
            } else if (bucket.status() == OrderStatus.CANCELLED || bucket.status() == OrderStatus.REJECTED) {
                acc.cancelledOrRejectedCount += bucket.count();
            }
            acc.grossOrderValue = acc.grossOrderValue.add(safeAmount(bucket.totalGrandTotal()));
        }

        for (DailyPaymentBucket bucket : paymentBuckets) {
            MutableDayAccumulator acc = byDate.computeIfAbsent(bucket.date(), d -> new MutableDayAccumulator());
            if (VERIFIED_PAYMENT_STATUSES.contains(bucket.status())) {
                acc.verifiedPaymentsAmount = acc.verifiedPaymentsAmount.add(safeAmount(bucket.totalAmount()));
            }
            if (CONFIRMED_REFUND_STATUSES.contains(bucket.status())) {
                acc.confirmedRefundsAmount = acc.confirmedRefundsAmount.add(safeAmount(bucket.totalRefundedAmount()));
            }
        }

        List<OrderTrendPointResponse> points = new ArrayList<>(byDate.size());
        for (Map.Entry<String, MutableDayAccumulator> entry : byDate.entrySet()) {
            MutableDayAccumulator acc = entry.getValue();
            BigDecimal gross = acc.grossOrderValue.setScale(2, RoundingMode.HALF_UP);
            BigDecimal verified = acc.verifiedPaymentsAmount.setScale(2, RoundingMode.HALF_UP);
            BigDecimal refunded = acc.confirmedRefundsAmount.setScale(2, RoundingMode.HALF_UP);
            BigDecimal net = verified.subtract(refunded).setScale(2, RoundingMode.HALF_UP);
            points.add(new OrderTrendPointResponse(
                    entry.getKey(),
                    acc.orderCount,
                    acc.deliveredCount,
                    acc.cancelledOrRejectedCount,
                    gross,
                    verified,
                    refunded,
                    net
            ));
        }
        return points;
    }

    @Override
    public List<PopularFoodItemStatsResponse> getPopularFoodItems(Instant from, Instant to, int limit) {
        validateDateRange(from, to);
        int boundedLimit = normalizeLimit(limit);
        return analyticsRepository.aggregatePopularFoodItems(from, to, boundedLimit);
    }

    @Override
    public List<RestaurantPerformanceResponse> getRestaurantPerformance(Instant from, Instant to, int limit) {
        validateDateRange(from, to);
        int boundedLimit = normalizeLimit(limit);
        List<RestaurantOrderAggregate> aggregates =
                analyticsRepository.aggregateTopRestaurants(from, to, boundedLimit);
        if (aggregates.isEmpty()) {
            return List.of();
        }

        List<String> restaurantIds = aggregates.stream()
                .map(RestaurantOrderAggregate::restaurantId)
                .toList();
        Map<String, Restaurant> restaurantById = new HashMap<>();
        restaurantRepository.findAllById(restaurantIds).forEach(r -> restaurantById.put(r.getId(), r));

        List<RestaurantPerformanceResponse> responses = new ArrayList<>(aggregates.size());
        for (RestaurantOrderAggregate agg : aggregates) {
            Restaurant entity = restaurantById.get(agg.restaurantId());
            String name = (entity != null && entity.getRestaurantName() != null)
                    ? entity.getRestaurantName()
                    : agg.restaurantName();
            BigDecimal fulfillmentRate = agg.totalOrders() > 0
                    ? computePercent(agg.deliveredOrders(), agg.totalOrders())
                    : null;

            responses.add(new RestaurantPerformanceResponse(
                    agg.restaurantId(),
                    name,
                    entity != null ? entity.isActive() : null,
                    entity != null ? entity.isAdminSuspended() : null,
                    entity != null ? entity.getAverageRating() : null,
                    agg.totalOrders(),
                    agg.deliveredOrders(),
                    agg.cancelledOrRejectedOrders(),
                    safeAmount(agg.grossOrderValue()),
                    safeAmount(agg.deliveredOrderValue()),
                    fulfillmentRate
            ));
        }
        return responses;
    }

    private static void validateDateRange(Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException("'from' timestamp must not be after 'to' timestamp.");
        }
    }

    private static int normalizeLimit(int requestedLimit) {
        if (requestedLimit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(requestedLimit, MAX_LIMIT);
    }

    private static long countAssignments(Map<DeliveryAssignmentStatus, Long> counts, DeliveryAssignmentStatus status) {
        return counts != null ? counts.getOrDefault(status, 0L) : 0L;
    }

    private static BigDecimal safeAmount(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : ZERO_AMOUNT;
    }

    private static BigDecimal computePercent(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(ONE_HUNDRED)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    private static final class MutableDayAccumulator {
        private long orderCount;
        private long deliveredCount;
        private long cancelledOrRejectedCount;
        private BigDecimal grossOrderValue = ZERO_AMOUNT;
        private BigDecimal verifiedPaymentsAmount = ZERO_AMOUNT;
        private BigDecimal confirmedRefundsAmount = ZERO_AMOUNT;
    }
}
