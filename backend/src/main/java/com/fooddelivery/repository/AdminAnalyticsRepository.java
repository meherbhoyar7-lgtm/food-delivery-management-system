package com.fooddelivery.repository;

import com.fooddelivery.domain.enums.DeliveryAssignmentStatus;
import com.fooddelivery.domain.enums.OrderStatus;
import com.fooddelivery.domain.enums.PaymentLifecycleStatus;
import com.fooddelivery.domain.enums.Role;
import com.fooddelivery.dto.response.PopularFoodItemStatsResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * MongoDB aggregation repository producing memory-safe pre-aggregated platform analytics buckets.
 */
public interface AdminAnalyticsRepository {

    DirectoryCountsAggregate fetchDirectoryCounts();

    List<OrderStatusBucket> aggregateOrdersByStatus(Instant from, Instant to);

    List<PaymentStatusBucket> aggregatePaymentsByStatus(Instant from, Instant to);

    Map<DeliveryAssignmentStatus, Long> aggregateDeliveryAssignmentsByStatus(Instant from, Instant to);

    List<DailyOrderBucket> aggregateDailyOrders(Instant from, Instant to);

    List<DailyPaymentBucket> aggregateDailyVerifiedPayments(Instant from, Instant to);

    List<PopularFoodItemStatsResponse> aggregatePopularFoodItems(Instant from, Instant to, int limit);

    List<RestaurantOrderAggregate> aggregateTopRestaurants(Instant from, Instant to, int limit);

    record DirectoryCountsAggregate(
            long totalUsers,
            long activeUsers,
            Map<Role, Long> usersByRole,
            long totalRestaurants,
            long activeRestaurants,
            long suspendedRestaurants,
            long totalDeliveryPartners,
            long activeDeliveryPartners,
            long availableDeliveryPartners
    ) {
    }

    record OrderStatusBucket(
            OrderStatus status,
            long count,
            BigDecimal totalGrandTotal
    ) {
    }

    record PaymentStatusBucket(
            PaymentLifecycleStatus status,
            long count,
            BigDecimal totalAmount,
            BigDecimal totalRefundedAmount
    ) {
    }

    record DailyOrderBucket(
            String date,
            OrderStatus status,
            long count,
            BigDecimal totalGrandTotal
    ) {
    }

    record DailyPaymentBucket(
            String date,
            PaymentLifecycleStatus status,
            BigDecimal totalAmount,
            BigDecimal totalRefundedAmount
    ) {
    }

    record RestaurantOrderAggregate(
            String restaurantId,
            String restaurantName,
            long totalOrders,
            long deliveredOrders,
            long cancelledOrRejectedOrders,
            BigDecimal grossOrderValue,
            BigDecimal deliveredOrderValue
    ) {
    }
}
